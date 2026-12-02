package org.twins.core.dao.specifications;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.SimplePagination;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;

import java.util.ArrayList;
import java.util.List;

/**
 * Executes GROUP BY + COUNT queries. Ordering is SQL-based (never in Java):
 * {@link GroupSort#COUNT} orders by the count aggregate, {@link GroupSort#VALUE} orders by
 * per-field order specifications (display-aware, e.g. i18n names) or by the raw group
 * expression for fields without a spec. Pagination is SQL LIMIT/OFFSET; the total group
 * count is fetched separately ({@link #countGroups}/{@link #countGroupsByProviders}).
 */
@Component
public class GroupQueryExecutor {
    /**
     * Hard cap on the number of groups returned by a single group query. Group rows are
     * materialized in memory (Criteria API cannot nest a grouped subquery in a COUNT), so
     * high-cardinality group fields would otherwise be able to pull millions of rows per
     * request. Exceeding the cap fails the request with
     * {@link ErrorCodeTwins#GROUP_COUNT_LIMIT_EXCEEDED} instead of silently loading rows.
     */
    public static final int MAX_GROUPS = 10000;

    @Autowired
    private EntityManager entityManager;

    public <E> List<Object[]> executeGroupedCount(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<String> groupFieldNames) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<E> root = query.from(entityClass);

        List<Expression<?>> groupBy = buildGroupBy(root, groupFieldNames);
        List<Selection<?>> selections = buildSelections(root, groupBy);

        query.multiselect(selections);
        applyFilter(query, root, filterSpec, cb);
        query.groupBy(groupBy);

        return entityManager.createQuery(query).getResultList();
    }

    /**
     * Ordered and paginated variant of {@link #executeGroupedCount(Class, Specification, List)}.
     * {@code valueOrderSpecs} is aligned with {@code groupFieldNames}; a null entry orders the
     * field by its raw group expression.
     */
    public <E> List<Object[]> executeGroupedCount(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<String> groupFieldNames,
            List<Specification<E>> valueOrderSpecs,
            GroupSort sort,
            SortDirection direction,
            SimplePagination pagination) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<E> root = query.from(entityClass);

        List<Expression<?>> groupBy = buildGroupBy(root, groupFieldNames);
        List<Selection<?>> selections = buildSelections(root, groupBy);

        query.multiselect(selections);
        applyFilter(query, root, filterSpec, cb);
        query.groupBy(groupBy);
        applyOrder(query, root, cb, groupBy, false, valueOrderSpecs, sort, direction);

        return entityManager.createQuery(query)
                .setFirstResult(pagination.getOffset())
                .setMaxResults(pagination.getLimit())
                .getResultList();
    }

    /**
     * Grouped count driven by {@link GroupExpressionProvider}s, so dimensions backed by JOINs
     * (dynamic twin fields, twin links) are supported — not only direct root fields.
     */
    public <E> List<Object[]> executeGroupedCountByProviders(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<GroupExpressionProvider<E>> groupProviders) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<E> root = query.from(entityClass);

        applyFilter(query, root, filterSpec, cb);
        List<Expression<?>> groupBy = buildGroupBy(root, query, groupProviders, cb);

        query.multiselect(buildSelections(root, groupBy, groupProviders, cb));
        query.groupBy(groupBy);

        return entityManager.createQuery(query).getResultList();
    }

    /**
     * Ordered and paginated variant of {@link #executeGroupedCountByProviders(Class, Specification, List)}.
     * {@code valueOrderSpecs} is aligned with {@code groupProviders}; a null entry orders the
     * field by its raw group expression.
     */
    public <E> List<Object[]> executeGroupedCountByProviders(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<GroupExpressionProvider<E>> groupProviders,
            List<Specification<E>> valueOrderSpecs,
            GroupSort sort,
            SortDirection direction,
            SimplePagination pagination) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<E> root = query.from(entityClass);

        applyFilter(query, root, filterSpec, cb);
        List<Expression<?>> groupBy = buildGroupBy(root, query, groupProviders, cb);
        boolean distinct = groupProviders.stream().anyMatch(GroupExpressionProvider::isDistinctGroup);

        query.multiselect(buildSelections(root, groupBy, groupProviders, cb));
        query.groupBy(groupBy);
        applyOrder(query, root, cb, groupBy, distinct, valueOrderSpecs, sort, direction);

        return entityManager.createQuery(query)
                .setFirstResult(pagination.getOffset())
                .setMaxResults(pagination.getLimit())
                .getResultList();
    }

    /**
     * Total number of groups for pagination metadata. Single-field plain path uses a scalar
     * {@code COUNT(DISTINCT field)} + null-group EXISTS check (constant memory). Multi-field
     * and provider paths fall back to counting group rows directly (Criteria API cannot nest
     * a grouped subquery in a COUNT) but capped at {@link #MAX_GROUPS} — see the constant
     * javadoc.
     */
    public <E> long countGroups(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<String> groupFieldNames) throws ServiceException {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        if (groupFieldNames.size() == 1) {
            return checkGroupCap(countDistinctSingleGroup(entityClass, filterSpec, groupFieldNames.get(0), cb));
        }
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<E> root = query.from(entityClass);
        List<Expression<?>> groupBy = buildGroupBy(root, groupFieldNames);
        query.multiselect(new ArrayList<Selection<?>>(groupBy));
        applyFilter(query, root, filterSpec, cb);
        query.groupBy(groupBy);
        return countCappedRows(query);
    }

    /**
     * Provider-backed variant of {@link #countGroups}. Provider expressions are JOIN-based,
     * so the scalar fast-path is not used; group rows are counted directly, capped at
     * {@link #MAX_GROUPS}.
     */
    public <E> long countGroupsByProviders(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<GroupExpressionProvider<E>> groupProviders) throws ServiceException {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<E> root = query.from(entityClass);
        applyFilter(query, root, filterSpec, cb);
        List<Expression<?>> groupBy = buildGroupBy(root, query, groupProviders, cb);
        query.multiselect(new ArrayList<Selection<?>>(groupBy));
        query.groupBy(groupBy);
        return countCappedRows(query);
    }

    /**
     * Scalar group count for a single plain field: {@code COUNT(DISTINCT field)} (SQL COUNT
     * excludes NULLs, so a null group is added back via an EXISTS check, matching the grouped
     * query semantics).
     */
    private <E> long countDistinctSingleGroup(Class<E> entityClass, Specification<E> filterSpec, String fieldName, CriteriaBuilder cb) {
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<E> root = query.from(entityClass);
        applyFilter(query, root, filterSpec, cb);
        query.select(cb.countDistinct(root.get(fieldName)));
        Long result = entityManager.createQuery(query).getSingleResult();
        long groups = result != null ? result : 0;
        if (hasNullGroup(entityClass, filterSpec, fieldName, cb)) {
            groups++;
        }
        return groups;
    }

    private <E> boolean hasNullGroup(Class<E> entityClass, Specification<E> filterSpec, String fieldName, CriteriaBuilder cb) {
        CriteriaQuery<Integer> query = cb.createQuery(Integer.class);
        Root<E> root = query.from(entityClass);
        Predicate predicate = filterSpec != null
                ? filterSpec.toPredicate(root, query, cb)
                : null;
        Predicate isNull = cb.isNull(root.get(fieldName));
        query.select(cb.literal(1));
        query.where(predicate == null ? isNull : cb.and(predicate, isNull));
        return !entityManager.createQuery(query)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    /**
     * Counts group rows of a grouped query, loading at most {@link #MAX_GROUPS} + 1 rows and
     * throwing {@link ErrorCodeTwins#GROUP_COUNT_LIMIT_EXCEEDED} when the cap is exceeded.
     */
    private long countCappedRows(CriteriaQuery<Object[]> query) throws ServiceException {
        List<Object[]> rows = entityManager.createQuery(query)
                .setMaxResults(MAX_GROUPS + 1)
                .getResultList();
        return checkGroupCap(rows.size());
    }

    private long checkGroupCap(long groups) throws ServiceException {
        if (groups > MAX_GROUPS) {
            throw new ServiceException(ErrorCodeTwins.GROUP_COUNT_LIMIT_EXCEEDED,
                    "Group query produces more than " + MAX_GROUPS + " groups — narrow the search criteria or choose lower-cardinality group fields");
        }
        return groups;
    }

    /**
     * ORDER BY for a grouped query. {@link GroupSort#COUNT}: the count aggregate in the requested
     * direction first, then the RAW group expressions ASC as tie-breaker so groups sharing the
     * same count keep a fixed order. Display-aware value specs are NOT applied in COUNT mode —
     * the raw expression gives the same determinism without display JOINs. {@link GroupSort#VALUE}:
     * per-field order in the requested direction — a field with a value order spec orders by it
     * (display-aware, e.g. i18n name; the spec also appends its expression to GROUP BY — SQL
     * requires ORDER BY expressions of a grouped query to be grouping expressions or aggregates),
     * a field without a spec orders by its raw group expression. A raw expression ASC is appended
     * after each spec order as tie-breaker for duplicate display values, keeping pagination stable.
     */
    private <E> void applyOrder(
            CriteriaQuery<Object[]> query,
            Root<E> root,
            CriteriaBuilder cb,
            List<Expression<?>> groupBy,
            boolean distinctCount,
            List<Specification<E>> valueOrderSpecs,
            GroupSort sort,
            SortDirection direction) {
        if (sort == GroupSort.COUNT) {
            Expression<Long> countExpr = distinctCount ? cb.countDistinct(root) : cb.count(root);
            appendOrder(query, direction == SortDirection.ASC ? cb.asc(countExpr) : cb.desc(countExpr));
            for (Expression<?> groupExpr : groupBy) {
                appendOrder(query, cb.asc(groupExpr));
            }
            return;
        }
        boolean ascending = direction != SortDirection.DESC;
        for (int i = 0; i < groupBy.size(); i++) {
            Specification<E> valueOrderSpec = valueOrderSpecs != null && i < valueOrderSpecs.size()
                    ? valueOrderSpecs.get(i) : null;
            if (valueOrderSpec != null) {
                // appends its expression to orderBy and groupBy (see applyOrder javadoc)
                valueOrderSpec.toPredicate(root, query, cb);
                appendOrder(query, cb.asc(groupBy.get(i)));
            } else {
                appendOrder(query, ascending ? cb.asc(groupBy.get(i)) : cb.desc(groupBy.get(i)));
            }
        }
    }

    private void appendOrder(CriteriaQuery<Object[]> query, Order order) {
        List<Order> orders = new ArrayList<>(query.getOrderList());
        orders.add(order);
        query.orderBy(orders);
    }

    private <E> List<Expression<?>> buildGroupBy(
            Root<E> root,
            CriteriaQuery<?> query,
            List<GroupExpressionProvider<E>> groupProviders,
            CriteriaBuilder cb) {
        List<Expression<?>> groupBy = new ArrayList<>(groupProviders.size());
        for (GroupExpressionProvider<E> provider : groupProviders) {
            // apply() may register JOINs on root as a side effect
            groupBy.add(provider.apply(root, query, cb));
        }
        return groupBy;
    }

    private <E> List<Selection<?>> buildSelections(
            Root<E> root,
            List<Expression<?>> groupBy,
            List<GroupExpressionProvider<E>> groupProviders,
            CriteriaBuilder cb) {
        List<Selection<?>> selections = new ArrayList<>(groupBy.size() + 1);
        selections.addAll(groupBy);
        boolean distinct = groupProviders.stream().anyMatch(GroupExpressionProvider::isDistinctGroup);
        // Hibernate renders count(root)/countDistinct(root) over the entity identifier.
        selections.add(distinct ? cb.countDistinct(root) : cb.count(root));
        return selections;
    }

    private <E> List<Expression<?>> buildGroupBy(Root<E> root, List<String> groupFieldNames) {
        List<Expression<?>> groupBy = new ArrayList<>(groupFieldNames.size());
        for (String fieldName : groupFieldNames) {
            groupBy.add(root.get(fieldName));
        }
        return groupBy;
    }

    private <E> List<Selection<?>> buildSelections(Root<E> root, List<Expression<?>> groupBy) {
        List<Selection<?>> selections = new ArrayList<>(groupBy.size() + 1);
        selections.addAll(groupBy);
        selections.add(entityManager.getCriteriaBuilder().count(root));
        return selections;
    }

    private <E> void applyFilter(CriteriaQuery<?> query, Root<E> root, Specification<E> filterSpec, CriteriaBuilder cb) {
        if (filterSpec != null) {
            Predicate predicate = filterSpec.toPredicate(root, query, cb);
            if (predicate != null) {
                query.where(predicate);
            }
        }
    }

}
