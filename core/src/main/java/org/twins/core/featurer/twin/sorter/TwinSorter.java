package org.twins.core.featurer.twin.sorter;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Nulls;
import jakarta.persistence.criteria.Order;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.annotations.FeaturerType;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.hibernate.query.SortDirection;
import org.hibernate.query.criteria.JpaOrder;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.function.Function;

@FeaturerType(id = FeaturerTwins.TYPE_41,
        name = "Twin Search Sorter",
        description = "Order twin search")
@Slf4j
public abstract class TwinSorter extends FeaturerTwins {

    @FeaturerParam(name = "NullsLast", description = "", order = 2, optional = true, defaultValue = "true")
    public static final FeaturerParamBoolean nullsLast = new FeaturerParamBoolean("nullsLast");

    public Function<Specification<TwinEntity>, Specification<TwinEntity>> createSort(HashMap<String, String> twinSorterParams, TwinClassFieldEntity twinClassFieldEntity, SortDirection direction) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, twinSorterParams);
        if (!checkCompatibleSorter(featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class)))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_SORTER_IS_INCOMPATIBLE, "The field typer " + twinClassFieldEntity.getFieldTyperFeaturerId() + " is not compatible with the sorter " + twinClassFieldEntity.getTwinSorterFeaturerId() + "; " + twinClassFieldEntity.logShort());

        log.info("Running featurer[{}].createSort with params: {}", this.getClass().getSimpleName(), properties.toString());
        return createSort(properties, twinClassFieldEntity, direction);
    }

    public abstract boolean checkCompatibleSorter(FieldTyper fieldTyper) throws ServiceException;

    public abstract Function<Specification<TwinEntity>, Specification<TwinEntity>> createSort(Properties properties, TwinClassFieldEntity twinClassFieldEntity, SortDirection direction) throws ServiceException;


    /**
     * Adds sorting by value (ASC or DESC) with explicit NULLS FIRST/LAST placement, and combines
     * with existing query orders.
     * <p>
     * Null precedence rides on the same ORDER BY item (native {@code nulls first/last} via
     * Hibernate {@link JpaOrder}). It must not be split into a separate null-position item (the
     * former {@code case when x is null} emulation): such an item would win over the value
     * direction (same-column tie-break is a no-op), and being an expression absent from the
     * select list it breaks SELECT DISTINCT queries (PG 42P10 "ORDER BY expressions must appear
     * in select list") — see docs/backlog/180. Sorting by columns taken from joins stays
     * incompatible with DISTINCT regardless of this (those columns are not selected either).
     *
     * @param orders    The list of Order clauses to append to
     * @param cb        The CriteriaBuilder
     * @param query     The CriteriaQuery
     * @param value     The expression to sort by
     * @param direction The sort direction (ASC or DESC)
     * @param nullsLast When true, rows with NULL sort value go last (first otherwise)
     */
    protected void addValueAndCombineOrders(List<Order> orders, CriteriaBuilder cb, CriteriaQuery<?> query, Expression<?> value, SortDirection direction, boolean nullsLast) {
        JpaOrder order = (JpaOrder) (direction.equals(SortDirection.DESCENDING) ? cb.desc(value) : cb.asc(value));
        order.nullPrecedence(nullsLast ? Nulls.LAST : Nulls.FIRST);
        orders.add(order);
        // Combine with existing orders
        List<Order> current = new ArrayList<>(query.getOrderList());
        current.addAll(orders);
        query.orderBy(current);
    }
}
