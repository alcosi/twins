package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchRepository;
import org.twins.core.domain.twinclass.TwinClassFieldSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassFieldSearchConfigGroupField;
import org.twins.core.enums.sort.TwinClassFieldSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code twin_class_field_search}) themselves — used by
 * the management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigSearchService extends EntitySearchService<TwinClassFieldSearchConfigSearch, TwinClassFieldSearchEntity, TwinClassFieldSearchConfigSortField, TwinClassFieldSearchConfigGroupField> {
    private final TwinClassFieldSearchRepository fieldSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinClassFieldSearchEntity> jpaSpecificationExecutor() {
        return fieldSearchRepository;
    }

    @Override
    public TwinClassFieldSearchConfigSearch newSearch() {
        return new TwinClassFieldSearchConfigSearch();
    }

    @Override
    protected TwinClassFieldSearchEntity newEntity() {
        return new TwinClassFieldSearchEntity();
    }

    @Override
    protected Class<TwinClassFieldSearchEntity> entityClass() {
        return TwinClassFieldSearchEntity.class;
    }

    @Override
    public Specification<TwinClassFieldSearchEntity> createFilterSpecification(TwinClassFieldSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, TwinClassFieldSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinClassFieldSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinClassFieldSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinClassFieldSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinClassFieldSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinClassFieldSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId)
        );
    }

    @Override
    protected TwinClassFieldSearchConfigSortField defaultSortField() {
        return TwinClassFieldSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinClassFieldSearchEntity> createSortSpecification(TwinClassFieldSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinClassFieldSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinClassFieldSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(TwinClassFieldSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> TwinClassFieldSearchEntity.Fields.forceSorting;
            case sorterFeaturerId -> TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(TwinClassFieldSearchEntity entity, TwinClassFieldSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case sorterFeaturerId -> entity.setFieldSorterFeaturerId((Integer) o);
        }
    }
}
