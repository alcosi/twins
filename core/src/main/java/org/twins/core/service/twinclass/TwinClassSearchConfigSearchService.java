package org.twins.core.service.twinclass;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchRepository;
import org.twins.core.domain.twinclass.TwinClassSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassSearchConfigGroupField;
import org.twins.core.enums.sort.TwinClassSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code twin_class_search}) themselves — used by
 * the management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class TwinClassSearchConfigSearchService extends EntitySearchService<TwinClassSearchConfigSearch, TwinClassSearchEntity, TwinClassSearchConfigSortField, TwinClassSearchConfigGroupField> {
    private final TwinClassSearchRepository classSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinClassSearchEntity> jpaSpecificationExecutor() {
        return classSearchRepository;
    }

    @Override
    public TwinClassSearchConfigSearch newSearch() {
        return new TwinClassSearchConfigSearch();
    }

    @Override
    protected TwinClassSearchEntity newEntity() {
        return new TwinClassSearchEntity();
    }

    @Override
    protected Class<TwinClassSearchEntity> entityClass() {
        return TwinClassSearchEntity.class;
    }

    @Override
    public Specification<TwinClassSearchEntity> createFilterSpecification(TwinClassSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, TwinClassSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinClassSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinClassSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinClassSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinClassSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinClassSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinClassSearchEntity.Fields.classSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinClassSearchEntity.Fields.classSorterFeaturerId)
        );
    }

    @Override
    protected TwinClassSearchConfigSortField defaultSortField() {
        return TwinClassSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinClassSearchEntity> createSortSpecification(TwinClassSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinClassSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinClassSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinClassSearchEntity.Fields.classSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(TwinClassSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> TwinClassSearchEntity.Fields.forceSorting;
            case sorterFeaturerId -> TwinClassSearchEntity.Fields.classSorterFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(TwinClassSearchEntity entity, TwinClassSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case sorterFeaturerId -> entity.setClassSorterFeaturerId((Integer) o);
        }
    }
}
