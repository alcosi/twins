package org.twins.core.featurer.twin.sorter;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.hibernate.query.SortDirection;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseUserField;

import java.util.Properties;
import java.util.function.Function;

import static org.twins.core.dao.specifications.CommonSpecification.toSortSpecification;

/**
 * Sorter for the base user twin fields (owner, assignee, creator): orders by the related user's
 * name through the to-one join. The field id picks the relation — that knowledge belongs to this
 * sorter, not to the search service.
 */
@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_4108,
        name = "Twin Sorter Base User Field",
        description = "Sort twins by the related user name (owner / assignee / creator base fields)")
public class TwinSorterBaseUserField extends TwinSorter {

    @Override
    public Function<Specification<TwinEntity>, Specification<TwinEntity>> createSort(Properties properties, TwinClassFieldEntity twinClassFieldEntity, SortDirection direction) throws ServiceException {
        boolean ascending = direction != SortDirection.DESCENDING;
        TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(twinClassFieldEntity.getId());
        if (basicField == null) {
            // no silent OWNER fallback: a miswired sorter must fail loudly, not sort by the wrong field
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_SORTER_IS_INCOMPATIBLE,
                    "Field " + twinClassFieldEntity.getId() + " is not a base user field");
        }
        String userRelation = switch (basicField) {
            case OWNER_USER_ID -> TwinEntity.Fields.ownerUser;
            case ASSIGNEE_USER_ID -> TwinEntity.Fields.assignerUserSpecOnly;
            case CREATOR_USER_ID -> TwinEntity.Fields.createdByUserSpecOnly;
            default -> throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_SORTER_IS_INCOMPATIBLE,
                    "Field " + twinClassFieldEntity.getId() + " is not a base user field");
        };
        Specification<TwinEntity> sortSpec = toSortSpecification(ascending, userRelation, UserEntity.Fields.name);
        return baseSpec -> baseSpec == null ? sortSpec : baseSpec.and(sortSpec);
    }

    @Override
    public boolean checkCompatibleSorter(FieldTyper fieldTyper) {
        return fieldTyper instanceof FieldTyperBaseUserField;
    }
}
