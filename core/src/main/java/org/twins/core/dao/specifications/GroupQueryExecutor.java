package org.twins.core.dao.specifications;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Executes GROUP BY + COUNT queries without ORDER BY and pagination: the Group API is limited
 * to low-cardinality fields by convention, so the full group list is small and is sorted and
 * paginated in memory by the caller ({@code EntitySearchService}). Sorting must happen in Java,
 * not SQL, because VALUE ordering follows the values displayed to the client (related entity
 * names, i18n), which the raw group columns (ids, i18n keys) do not represent.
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
