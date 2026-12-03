package org.twins.core.featurer.twin.sorter;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.hibernate.query.SortDirection;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.dao.i18n.specifications.I18nSpecification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseStatusField;
import org.twins.core.service.auth.AuthService;

import java.util.Properties;
import java.util.function.Function;

/**
 * Sorter for the base status twin field: orders by the translated status name in the api user
 * locale through the twinStatus join and its nameI18nTranslationsSpecOnly association.
 */
@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_4109,
        name = "Twin Sorter Base Status Field",
        description = "Sort twins by the translated status name (base status field)")
public class TwinSorterBaseStatusField extends TwinSorter {

    @Lazy
    @Autowired
    private AuthService authService;

    @Override
    public Function<Specification<TwinEntity>, Specification<TwinEntity>> createSort(Properties properties, TwinClassFieldEntity twinClassFieldEntity, SortDirection direction) throws ServiceException {
        boolean ascending = direction != SortDirection.DESCENDING;
        Specification<TwinEntity> sortSpec = I18nSpecification.toSortSpecificationDirect(ascending, authService.getApiUser().getLocale(),
                TwinEntity.Fields.twinStatus, TwinStatusEntity.Fields.nameI18nTranslationsSpecOnly);
        return baseSpec -> baseSpec == null ? sortSpec : baseSpec.and(sortSpec);
    }

    @Override
    public boolean checkCompatibleSorter(FieldTyper fieldTyper) {
        return fieldTyper instanceof FieldTyperBaseStatusField;
    }
}
