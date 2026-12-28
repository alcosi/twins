package org.twins.core.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ErrorCodeCommon;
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
        Page<E> page = jpaSpecificationExecutor().findAll(spec, pageable(pagination));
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
     * Pre-query mutation hook, invoked once per paged {@link #search} and once per unpaged
     * {@link #findAllUnpaged} before the filter specification is built (e.g. twin runs the upfront
     * DBU system-class check there). Default no-op. count and searchIds keep their legacy semantics
     * without it.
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
        SingularAttribute<? super E, ?> idAttribute = entityIdAttribute();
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
     * Unpaginated fetch for callers that need the whole selection in memory, without a count query:
     * reads at most maxResult + 1 rows and rejects the overflow. Runs the {@link #prepareSearch}
     * hook first (same pre-query guards as the paged pipeline); the sort spec is applied to the
     * fetch only.
     */
    public List<E> findAllUnpaged(S search, Specification<E> sort, long maxResult) throws ServiceException {
        if (search == null) {
            search = newSearch();
        }
        prepareSearch(search);
        Specification<E> filter = createFilterSpecification(search);
        Specification<E> fetchSpec = sort == null ? filter : filter.and(sort);
        // one row over the limit is the overflow marker, so no separate count query is needed
        List<E> result = jpaSpecificationExecutor().findBy(fetchSpec, query -> query.limit(Math.toIntExact(maxResult + 1)).all());
        if (result.size() > maxResult) {
            throw new ServiceException(ErrorCodeTwins.SEARCH_RESULT_LIMIT_EXCEEDED,
                    "search result exceeds limit " + maxResult);
        }
        return result;
    }

    /**
     * The entity id attribute, resolved from the JPA metamodel. The id type is taken from the
     * metamodel itself: most platform entities use UUID ids, but there are exceptions (e.g.
     * FeaturerEntity with an Integer id) - requiring UUID broke every paged search for them.
     * Plain unit-test instantiations (no injected EntityManager) override this to a stub.
     */
    protected SingularAttribute<? super E, ?> entityIdAttribute() {
        EntityType<E> entityType = entityManager.getMetamodel().entity(entityClass());
        return entityType.getId(entityType.getIdType().getJavaType());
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
        SingularAttribute<? super E, ?> idAttribute = entityIdAttribute();
        if (!UUID.class.equals(idAttribute.getJavaType())) // searchIds returns UUIDs, so it is not applicable to entities with another id type
            throw new ServiceException(ErrorCodeCommon.NOT_IMPLEMENTED, "searchIds is not supported for " + entityClass().getSimpleName() + ": id is not UUID");
        query.select(root.<UUID>get(idAttribute.getName())).where(spec.toPredicate(root, query, cb));
        List<UUID> ids = entityManager.createQuery(query).setMaxResults(limit + 1).getResultList();
        if (ids.size() > limit)
            log.warn("searchIds matched more than limit[{}] entities, capped - entities beyond the cap are missed", limit);
        return Set.copyOf(ids.subList(0, Math.min(ids.size(), limit)));
    }

    /**
     * Client-requested sorts via {@link #createSortSpecification} (Specification-based — never
     * Pageable sort, see docs/api_sorting_architecture.md); map iteration order defines ORDER BY
     * precedence. Empty sorts are a no-op. {@code pagination} is unused (kept for call-site
     * compatibility with configured search).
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
            List<GF> fieldOrder) throws ServiceException {
        List<GroupResult<E, GF>> results = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            E entity = newEntity();
            int i = 0;
            for (GF field : fieldOrder) {
                mapGroupedField(entity, field, row[i]);
                i++;
            }
            results.add(new GroupResult<E, GF>()
                    .setEntity(entity)
                    .setCount((Long) row[i])
                    .setGroupFields(new LinkedHashSet<>(fieldOrder)));
        }
        return results;
    }

    public abstract void mapGroupedField(E entity, GF field, Object o) throws ServiceException;

    protected abstract E newEntity();

    /**
     * Group ordering is SQL-based (never in Java): {@link GroupSort#COUNT} orders by the count
     * aggregate with raw group values ASC as tie-breaker (display-aware specs are not applied —
     * the raw expression gives the same determinism without display JOINs); {@link GroupSort#VALUE}
     * orders by the values displayed to the client (related entity names, i18n) via per-field
     * order specs ({@link #createGroupSortFieldSpecification}), falling back to the raw group
     * column for fields without a spec. Pagination is SQL LIMIT/OFFSET; the total group count
     * is fetched separately (scalar COUNT(DISTINCT) fast-path for a single plain field,
     * capped row counting otherwise — Criteria API cannot nest a grouped subquery in a COUNT).
     */
    public PaginationResult<GroupResult<E, GF>> groupByFields(S search, Set<GF> groupFields, GroupSort sort, SortDirection direction, SimplePagination pagination) throws ServiceException {
        PaginationUtils.validatePagination(pagination);
        if (search == null)
            search = newSearch();

        if (groupFields == null || groupFields.isEmpty()) {
            long total = jpaSpecificationExecutor().count(createFilterSpecification(search));
            PaginationResult<GroupResult<E, GF>> result = new PaginationResult<>();
            result
                    .setList(total > 0 && pagination.getOffset() == 0 ? List.of(new GroupResult<E, GF>().setCount(total)) : List.of())
                    .setTotal(total > 0 ? 1 : 0)
                    .setOffset(pagination.getOffset())
                    .setLimit(pagination.getLimit());
            return result;
        }

        List<GF> fieldOrder = new ArrayList<>(groupFields);
        GroupSort effectiveSort = sort == null ? GroupSort.COUNT : sort;
        SortDirection effectiveDirection = direction == null ? SortDirection.DESC : direction;

        Specification<E> filterSpec = createFilterSpecification(search);
        // display-aware specs are applied only in VALUE mode (COUNT mode tie-breaks by raw values)
        List<Specification<E>> valueOrderSpecs = effectiveSort == GroupSort.VALUE
                ? buildGroupValueOrderSpecs(fieldOrder, effectiveDirection) : null;
        List<Object[]> rows;
        long total;
        List<GroupExpressionProvider<E>> providers = resolveGroupProviders(search, fieldOrder);
        if (providers != null) {
            total = groupQueryExecutor.countGroupsByProviders(entityClass(), filterSpec, providers);
            rows = total == 0 ? List.of()
                    : groupQueryExecutor.executeGroupedCountByProviders(entityClass(), filterSpec, providers, valueOrderSpecs, effectiveSort, effectiveDirection, pagination);
        } else {
            List<String> entityGroupFields = new ArrayList<>(fieldOrder.size());
            for (var field : fieldOrder)
                entityGroupFields.add(convertToEntityField(field));
            total = groupQueryExecutor.countGroups(entityClass(), filterSpec, entityGroupFields);
            rows = total == 0 ? List.of()
                    : groupQueryExecutor.executeGroupedCount(entityClass(), filterSpec, entityGroupFields, valueOrderSpecs, effectiveSort, effectiveDirection, pagination);
        }

        PaginationResult<GroupResult<E, GF>> result = new PaginationResult<>();
        result
                .setList(mapGroupResults(rows, fieldOrder))
                .setTotal(total)
                .setOffset(pagination.getOffset())
                .setLimit(pagination.getLimit());
        return result;
    }

    /**
     * Per-field VALUE order specs aligned with {@code fieldOrder} (a null entry orders the field
     * by its raw group expression). Built only for {@link GroupSort#VALUE} mode.
     */
    private List<Specification<E>> buildGroupValueOrderSpecs(List<GF> fieldOrder, SortDirection direction) throws ServiceException {
        List<Specification<E>> specs = new ArrayList<>(fieldOrder.size());
        for (GF field : fieldOrder)
            specs.add(createGroupSortFieldSpecification(field, direction));
        return specs;
    }

    /**
     * VALUE order specification for one group field, applied only in {@link GroupSort#VALUE} mode
     * ({@link GroupSort#COUNT} tie-breaks by the raw group expression — see
     * {@code GroupQueryExecutor.applyOrder}). Default {@code null}: the executor orders by the
     * raw group expression (correct for enums, booleans, numbers, dates, strings; deterministic
     * but NOT display-aware for UUID values). Override for group fields displayed via related
     * entities or i18n (e.g. twin class name) and order by the display value instead. The spec
     * must also append its order expression to GROUP BY (SQL requires ORDER BY expressions of a
     * grouped query to be grouping expressions or aggregates) — use
     * {@code CommonSpecification.toSortSpecificationGrouped} or
     * {@code I18nSpecification.toSortSpecificationGroupedDirect}. Only to-one joins are allowed
     * in the spec — a to-many join would inflate COUNT.
     */
    protected Specification<E> createGroupSortFieldSpecification(GF field, SortDirection direction) throws ServiceException {
        return null;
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
