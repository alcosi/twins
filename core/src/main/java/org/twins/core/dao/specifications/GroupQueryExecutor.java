package org.twins.core.dao.specifications;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import org.cambium.common.pagination.SimplePagination;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;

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
     * Total number of groups for pagination metadata. Criteria API cannot express
     * {@code SELECT COUNT(*) FROM (grouped subquery)}, so the group rows are counted directly
     * (cheap — the Group API is limited to low-cardinality fields by convention).
     */
    public <E> long countGroups(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<String> groupFieldNames) {
        return executeGroupedCount(entityClass, filterSpec, groupFieldNames).size();
    }

    /**
     * Provider-backed variant of {@link #countGroups}.
     */
    public <E> long countGroupsByProviders(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<GroupExpressionProvider<E>> groupProviders) {
        return executeGroupedCountByProviders(entityClass, filterSpec, groupProviders).size();
    }

    /**
     * ORDER BY for a grouped query. {@link GroupSort#COUNT}: the count aggregate in the requested
     * direction first, then group values ASC as tie-breaker so groups sharing the same count keep
     * a fixed order. {@link GroupSort#VALUE}: group values in the requested direction (unique
     * group key combinations make the order fully deterministic). Fields with a value order spec
     * order by it (display-aware, e.g. i18n name); the spec also appends its expression to
     * GROUP BY — SQL requires ORDER BY expressions of a grouped query to be grouping expressions
     * or aggregates. Fields without a spec order by their raw group expression.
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
            List<Order> orders = new ArrayList<>(query.getOrderList());
            orders.add(direction == SortDirection.ASC ? cb.asc(countExpr) : cb.desc(countExpr));
            query.orderBy(orders);
        }
        // COUNT tie-breaker is always ASC; VALUE ordering uses the requested direction
        boolean ascendingValues = sort == GroupSort.VALUE ? direction != SortDirection.DESC : true;
        for (int i = 0; i < groupBy.size(); i++) {
            Specification<E> valueOrderSpec = valueOrderSpecs != null && i < valueOrderSpecs.size()
                    ? valueOrderSpecs.get(i) : null;
            if (valueOrderSpec != null) {
                // appends its expression to orderBy and groupBy (see applyOrder javadoc)
                valueOrderSpec.toPredicate(root, query, cb);
            } else {
                List<Order> orders = new ArrayList<>(query.getOrderList());
                orders.add(ascendingValues ? cb.asc(groupBy.get(i)) : cb.desc(groupBy.get(i)));
                query.orderBy(orders);
            }
        }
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
