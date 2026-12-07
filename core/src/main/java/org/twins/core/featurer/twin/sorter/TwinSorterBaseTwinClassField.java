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
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseTwinClassField;
import org.twins.core.service.auth.AuthService;

import java.util.Properties;
import java.util.function.Function;

/**
 * Sorter for the base twin class field: orders by the translated class name in the api user
 * locale through the twinClass join and its nameI18nTranslationsSpecOnly association.
 */
@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_4110,
        name = "Twin Sorter Base Twin Class Field",
        description = "Sort twins by the translated twin class name (base twin class field)")
public class TwinSorterBaseTwinClassField extends TwinSorter {

    @Lazy
    @Autowired
    private AuthService authService;

    @Override
    public Function<Specification<TwinEntity>, Specification<TwinEntity>> createSort(Properties properties, TwinClassFieldEntity twinClassFieldEntity, SortDirection direction) throws ServiceException {
        boolean ascending = direction != SortDirection.DESCENDING;
        Specification<TwinEntity> sortSpec = I18nSpecification.toSortSpecificationDirect(ascending, authService.getApiUser().getLocale(),
                TwinEntity.Fields.twinClass, TwinClassEntity.Fields.nameI18nTranslationsSpecOnly);
        return baseSpec -> baseSpec == null ? sortSpec : baseSpec.and(sortSpec);
    }

    @Override
    public boolean checkCompatibleSorter(FieldTyper fieldTyper) {
        return fieldTyper instanceof FieldTyperBaseTwinClassField;
    }
}
