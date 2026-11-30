package org.twins.core.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.SingularAttribute;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.MapUtils;
import org.cambium.common.util.PaginationUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.specifications.GroupQueryExecutor;
import org.twins.core.domain.GroupResult;
import org.twins.core.domain.search.EntitySearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.auth.AuthService;

import java.util.*;

@Slf4j
public abstract class EntitySearchService<S extends EntitySearch<E>, E, SF, GF> {
    @Autowired
    protected AuthService authService;
    @Autowired
    protected GroupQueryExecutor groupQueryExecutor;
    @Autowired
    protected EntityManager entityManager;

    public abstract JpaSpecificationExecutor<E> jpaSpecificationExecutor();

    public abstract S newSearch();

    protected abstract Class<E> entityClass();

    public abstract Specification<E> createFilterSpecification(S search, UUID domainId, Locale locale) throws ServiceException;

    public abstract Specification<E> createSortSpecification(SF sortField, SortDirection sortDirection, Locale locale) throws ServiceException;

    public abstract String convertToEntityField(GF groupFields) throws ServiceException;

    public PaginationResult<E> search(S search, SimplePagination pagination) throws ServiceException {
        return search(search, pagination, null, null);
    }

    public PaginationResult<E> search(S search, SimplePagination pagination, SF sortField, SortDirection sortDirection) throws ServiceException {
        Map<SF, SortDirection> sortFields = sortField != null
                ? Map.of(sortField, sortDirection != null ? sortDirection : defaultSortDirection())
                : Collections.emptyMap();
        return search(search, pagination, sortFields);
    }

    /**
     * Default sort field applied when the caller passes no sortField.
     * Every search service must explicitly declare its default;
     * returning null keeps legacy behavior: no ORDER BY.
     */
    protected abstract SF defaultSortField();

    /**
     * Direction of the entity default sort. ASC is the platform default; override for entities
     * whose natural listing order is descending (e.g. twin: CREATED_AT DESC).
     */
    protected SortDirection defaultSortDirection() {
        return SortDirection.ASC;
    }

    /** The default sort as a single-entry map (empty when {@link #defaultSortField()} is null). */
    protected Map<SF, SortDirection> defaultSortMap() {
        SF sortField = defaultSortField();
        return sortField == null ? Collections.emptyMap() : Map.of(sortField, defaultSortDirection());
    }

    /**
     * Paged search with explicit client sorts (map iteration order = ORDER BY precedence).
     * A null or empty sort map falls back to the entity default sort ({@link #defaultSortMap()}).
     */
    public PaginationResult<E> search(S search, SimplePagination pagination, Map<SF, SortDirection> sortFields) throws ServiceException {
        if (search == null)
            search = newSearch();
        prepareSearch(search);
        if (MapUtils.isEmpty(sortFields))
            sortFields = defaultSortMap();
        Specification<E> spec = addClientSorting(sortFields, pagination, createFilterSpecification(search));
        spec = addSortTieBreaker(spec);
        Page<E> page = jpaSpecificationExecutor().findAll(spec, pageable(pagination.setSort(null)));
        return PaginationUtils.convertInPaginationResult(page, pagination);
    }

    /**
     * Offset/limit → Pageable for the paged {@link #search}. The platform default is the strict
     * page-index conversion ({@link PaginationUtils#pageableOffset}): an offset that is not a
     * multiple of the limit is rejected. Override for entities that must accept arbitrary offsets
     * (twin: concat executor child windows) with an offset-based pageable.
     */
    protected Pageable pageable(SimplePagination pagination) throws ServiceException {
        return PaginationUtils.pageableOffset(pagination);
    }

    /**
     * Pre-query mutation hook, invoked once per paged {@link #search} before the filter
     * specification is built (e.g. twin runs the upfront DBU system-class check there). Default
     * no-op. Only the paged pipeline calls it — count, searchIds and the unpaged list keep their
     * legacy semantics without it.
     */
    protected void prepareSearch(S search) throws ServiceException {
    }

    /**
     * Whether the entity id is appended as the last ORDER BY key (default on). Sort keys are not
     * unique, and without a tie breaker separate page requests may return duplicates/skips on equal
     * keys. The id is the PK, so the extra key is practically free. Override to false only when the
     * order must stay fully caller-defined.
     */
    protected boolean sortTieBreakerEnabled() {
        return true;
    }

    /**
     * Appends the entity id (from the JPA metamodel) as the last order key to make the total order
     * deterministic — see {@link #sortTieBreakerEnabled()}. Specification-based (the pagination
     * query sort is always nulled before this runs, so no pageable sort can replace these orders).
     */
    protected Specification<E> addSortTieBreaker(Specification<E> specification) {
        if (!sortTieBreakerEnabled())
            return specification;
        SingularAttribute<? super E, UUID> idAttribute = entityIdAttribute();
        Specification<E> tieBreaker = (root, query, cb) -> {
            if (!query.getResultType().equals(Long.class)) { // count query, same guard as sort specifications
                List<Order> current = new ArrayList<>(query.getOrderList());
                current.add(cb.asc(root.get(idAttribute))); // the tie breaker must stay the last order key
                query.orderBy(current);
            }
            return cb.conjunction();
        };
        return specification == null ? tieBreaker : specification.and(tieBreaker);
    }

    /**
     * No-pagination search: the whole filtered list, ordered by the entity default sort
     * ({@link #defaultSortField()}, ASC); a null default sort field keeps no ORDER BY.
     */
    public List<E> search(S search) throws ServiceException {
        if (search == null)
            search = newSearch();
        Specification<E> spec = createFilterSpecification(search);
        SF defaultSortField = defaultSortField();
        if (defaultSortField != null) {
            Specification<E> sortSpec = createSortSpecification(defaultSortField, SortDirection.ASC, authService.getApiUser().getLocale());
            if (sortSpec != null)
                spec = Specification.allOf(spec, sortSpec);
        }
        return jpaSpecificationExecutor().findAll(spec);
    }

    /**
     * No-pagination search over a projection: entities are converted to the projection type by
     * Spring Data inside the same query (see spring-projects/spring-data-jpa#430). No ORDER BY.
     */
    public <R> List<R> search(S search, Class<R> projection) throws ServiceException {
        if (search == null)
            search = newSearch();
        return jpaSpecificationExecutor().findBy(createFilterSpecification(search), q -> q.as(projection).all());
    }

    /**
     * The entity id attribute, resolved from the JPA metamodel (platform ids are UUID).
     * Plain unit-test instantiations (no injected EntityManager) override this to a stub.
     */
    protected SingularAttribute<? super E, UUID> entityIdAttribute() {
        return entityManager.getMetamodel().entity(entityClass()).getId(UUID.class);
    }

    /**
     * Ids of the entities matched by the search: single-column criteria query over the filter
     * specification — no entities, no pagination, no count. At most {@code limit} ids are
     * returned; the {@code limit + 1} trick detects truncation and warns (no extra count query).
     */
    public Set<UUID> searchIds(S search, int limit) throws ServiceException {
        if (limit < 1)
            throw new ServiceException(ErrorCodeTwins.PAGINATION_LIMIT_ERROR);
        if (search == null)
            search = newSearch();
        Specification<E> spec = createFilterSpecification(search);
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<UUID> query = cb.createQuery(UUID.class);
        Root<E> root = query.from(entityClass());
        query.select(root.get(entityIdAttribute())).where(spec.toPredicate(root, query, cb));
        List<UUID> ids = entityManager.createQuery(query).setMaxResults(limit + 1).getResultList();
        if (ids.size() > limit)
            log.warn("searchIds matched more than limit[{}] entities, capped - entities beyond the cap are missed", limit);
        return Set.copyOf(ids.subList(0, Math.min(ids.size(), limit)));
    }

    /**
     * Client-requested sorts via {@link #createSortSpecification} (Specification-based — never
     * Pageable sort, see docs/api_sorting_architecture.md); map iteration order defines ORDER BY
     * precedence. The pagination query sort is cleared when sorts are applied — the two sort
     * sources must not conflict (Spring Data JPA #2253). Empty sorts are a no-op.
     */
    protected Specification<E> addClientSorting(Map<SF, SortDirection> clientSorts, SimplePagination pagination, Specification<E> specification) throws ServiceException {
        if (MapUtils.isEmpty(clientSorts))
            return specification;
        preloadSortFields(clientSorts.keySet());
        Locale locale = authService.getApiUser().getLocale();
        for (var entry : clientSorts.entrySet()) {
            var sortSpec = createSortSpecification(entry.getKey(), entry.getValue(), locale);
            if (sortSpec != null)
                specification = Specification.allOf(specification, sortSpec);
        }
        if (pagination != null)
            pagination.setSort(null);
        return specification;
    }

    /**
     * Bulk preload hook for sort field metadata, invoked once per {@link #addClientSorting} before
     * the per-field {@link #createSortSpecification} loop. Default no-op: enum sort fields carry no
     * metadata. Override when the sort field type is a dynamic id whose metadata
     * {@code createSortSpecification} resolves field-by-field (e.g. twin class fields): the override
     * batch-loads that metadata in one query and either fills it into the sort keys or warms the
     * persistence context, so the per-field lookups no longer hit the DB (N+1 guard).
     */
    protected void preloadSortFields(Set<SF> sortFields) throws ServiceException {
    }

    public Map<GF, Long> groupByFields(S search, GF groupField) throws ServiceException {
        if (search == null)
            search = newSearch();
        Specification<E> filterSpec = createFilterSpecification(search);
        var entityGroupFields = List.of(convertToEntityField(groupField));
        List<Object[]> rows = groupQueryExecutor.executeGroupedCount(entityClass(), filterSpec, entityGroupFields);
        Map<GF, Long> resultMap = new HashMap<>();
        for (Object[] result : rows) resultMap.put((GF) result[0], (Long) result[1]);
        return resultMap;
    }

    public List<GroupResult<E, GF>> groupByFields(S search, Set<GF> groupFields) throws ServiceException {
        if (search == null)
            search = newSearch();

        if (groupFields == null || groupFields.isEmpty()) {
            long total = jpaSpecificationExecutor().count(createFilterSpecification(search));
            return List.of(new GroupResult<E, GF>().setCount(total));
        }

        List<GF> fieldOrder = new ArrayList<>(groupFields);
        return mapGroupResults(loadGroupRows(search, fieldOrder), fieldOrder);
    }

    private List<Object[]> loadGroupRows(S search, List<GF> fieldOrder) throws ServiceException {
        Specification<E> filterSpec = createFilterSpecification(search);
        List<GroupExpressionProvider<E>> providers = resolveGroupProviders(search, fieldOrder);
        if (providers != null) {
            return groupQueryExecutor.executeGroupedCountByProviders(entityClass(), filterSpec, providers);
        }
        List<String> entityGroupFields = new ArrayList<>(fieldOrder.size());
        for (var field : fieldOrder) {
            entityGroupFields.add(convertToEntityField(field));
        }
        return groupQueryExecutor.executeGroupedCount(entityClass(), filterSpec, entityGroupFields);
    }

    /**
     * Opt-in hook for services whose group dimensions need JOINs (dynamic fields, links).
     * Default {@code null} keeps the legacy {@link #convertToEntityField(GF)} String path
     * (direct root fields only). Override to return one provider per groupField, in the SAME
     * order as {@code fieldOrder} (the row columns are read back in that order).
     */
    protected List<GroupExpressionProvider<E>> resolveGroupProviders(S search, List<GF> fieldOrder) throws ServiceException {
        return null;
    }

    private List<GroupResult<E, GF>> mapGroupResults(
            List<Object[]> rows,
            List<GF> fieldOrder) {
        return rows.stream().map(row -> {
            E entity = newEntity();
            int i = 0;
            for (GF field : fieldOrder) {
                mapGroupedField(entity, field, row[i]);
                i++;
            }
            return new GroupResult<E, GF>()
                    .setEntity(entity)
                    .setCount((Long) row[i])
                    .setGroupFields(new LinkedHashSet<>(fieldOrder));
        }).toList();
    }

    public abstract void mapGroupedField(E entity, GF field, Object o);

    protected abstract E newEntity();

    /**
     * The Group API is limited to low-cardinality fields by convention, so the full group list
     * is small: rows are loaded unpaginated, then sorted and paginated in memory. Sorting happens
     * in Java (not SQL ORDER BY) because {@link GroupSort#VALUE_ASC}/{@link GroupSort#VALUE_DESC}
     * must follow the values displayed to the client (related entity names, i18n), which the raw
     * group columns (ids, i18n keys) do not represent.
     */
    public PaginationResult<GroupResult<E, GF>> groupByFields(S search, Set<GF> groupFields, GroupSort sort, SimplePagination pagination) throws ServiceException {
        if (search == null)
            search = newSearch();

        if (groupFields == null || groupFields.isEmpty()) {
            long total = jpaSpecificationExecutor().count(createFilterSpecification(search));
            PaginationResult<GroupResult<E, GF>> result = new PaginationResult<>();
            result
                    .setList(List.of(new GroupResult<E, GF>().setCount(total)))
                    .setTotal(1)
                    .setOffset(pagination.getOffset())
                    .setLimit(pagination.getLimit());
            return result;
        }

        List<GF> fieldOrder = new ArrayList<>(groupFields);
        List<Object[]> rows = loadGroupRows(search, fieldOrder);
        List<GroupResult<E, GF>> results = mapGroupResults(sortGroupRows(rows, fieldOrder, sort), fieldOrder);
        int total = results.size();
        int from = Math.min(pagination.getOffset(), total);
        int to = Math.min(from + pagination.getLimit(), total);
        PaginationResult<GroupResult<E, GF>> pr = new PaginationResult<>();
        pr.setList(results.subList(from, to));
        pr.setTotal((long) total);
        pr.setOffset(pagination.getOffset());
        pr.setLimit(pagination.getLimit());
        return pr;
    }

    /**
     * Bulk preload hook for group sort keys, invoked once before key extraction in
     * {@link #sortGroupRows}. Default no-op. Override (together with {@link #toGroupSortValue})
     * when sort keys resolve related/i18n data: batch-load it here so key extraction does not
     * hit the DB per row (N+1 guard).
     */
    protected void preloadGroupSortValues(List<Object[]> rows, List<GF> fieldOrder) throws ServiceException {
    }

    /**
     * Converts a raw grouped row value into a sort key for {@link GroupSort#VALUE_ASC}/{@link GroupSort#VALUE_DESC}
     * ordering and the COUNT_* tie-breaker. Default returns the raw value as-is (correct for
     * enums, booleans, numbers, dates, strings). UUID group values (related entities) sort
     * deterministically but NOT by their displayed name — override in services whose group
     * values are displayed via related entities or i18n and return the display string instead.
     */
    protected Comparable<?> toGroupSortValue(GF field, Object rawValue) throws ServiceException {
        if (rawValue == null || rawValue instanceof Comparable<?>) {
            return (Comparable<?>) rawValue;
        }
        return String.valueOf(rawValue);
    }

    private List<Object[]> sortGroupRows(List<Object[]> rows, List<GF> fieldOrder, GroupSort sort) throws ServiceException {
        final GroupSort effectiveSort = sort == null ? GroupSort.COUNT_DESC : sort;
        int countIdx = fieldOrder.size();

        preloadGroupSortValues(rows, fieldOrder);

        // Precompute sort keys once per row: toGroupSortValue may resolve related/i18n data
        record RowWithKeys(Object[] row, Comparable<?>[] keys) {
        }
        List<RowWithKeys> decorated = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Comparable<?>[] keys = new Comparable<?>[countIdx + 1];
            for (int i = 0; i < countIdx; i++) {
                keys[i] = toGroupSortValue(fieldOrder.get(i), row[i]);
            }
            keys[countIdx] = (Long) row[countIdx];
            decorated.add(new RowWithKeys(row, keys));
        }

        decorated.sort((r1, r2) -> {
            switch (effectiveSort) {
                case VALUE_ASC, VALUE_DESC -> {
                    // group key combinations are unique, so value ordering is fully deterministic
                    int sign = effectiveSort == GroupSort.VALUE_ASC ? 1 : -1;
                    for (int i = 0; i < countIdx; i++) {
                        int c = compareGroupKeys(r1.keys()[i], r2.keys()[i]);
                        if (c != 0) {
                            return sign * c;
                        }
                    }
                    return 0;
                }
                case COUNT_ASC, COUNT_DESC -> {
                    int sign = effectiveSort == GroupSort.COUNT_ASC ? 1 : -1;
                    int c = Long.compare((Long) r1.keys()[countIdx], (Long) r2.keys()[countIdx]);
                    if (c != 0) {
                        return sign * c;
                    }
                    // tie-breaker: group values ASC so groups sharing the same count keep a fixed order
                    for (int i = 0; i < countIdx; i++) {
                        c = compareGroupKeys(r1.keys()[i], r2.keys()[i]);
                        if (c != 0) {
                            return c;
                        }
                    }
                    return 0;
                }
            }
            return 0;
        });
        return decorated.stream().map(RowWithKeys::row).toList();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int compareGroupKeys(Comparable a, Comparable b) {
        if (a == b) {
            return 0;
        }
        if (a == null) {
            return 1; // nulls last
        }
        if (b == null) {
            return -1;
        }
        return a.compareTo(b);
    }

    protected Specification<E> createFilterSpecification(S search) throws ServiceException {
        var apiUser = authService.getApiUser();
        return createFilterSpecification(search, apiUser.getDomainId(), apiUser.getLocale());
    }

    public Long count(Specification<E> spec) throws ServiceException {
        return jpaSpecificationExecutor().count(spec);
    }

    public Long count(S search) throws ServiceException {
        return count(createFilterSpecification(search));
    }

    public Long count(List<S> searchList) throws ServiceException {
        Specification<E> spec = (root, query, builder) -> builder.disjunction();
        for (var search : searchList)
            spec = spec.or(createFilterSpecification(search));
        return count(spec);
    }

    public Map<String, Long> countBatch(Map<String, S> searchMap) throws ServiceException {
        Map<String, Long> result = new HashMap<>();
        for (Map.Entry<String, S> entry : searchMap.entrySet())
            result.put(entry.getKey(), count(entry.getValue()));
        return result;
    }

    public boolean exists(Specification<E> spec) throws ServiceException {
        return jpaSpecificationExecutor().exists(spec);
    }

    public boolean exists(S search) throws ServiceException {
        return exists(createFilterSpecification(search));
    }

}
