package org.twins.core.service.twinstatus;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchRepository;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinStatusSearchConfigGroupField;
import org.twins.core.enums.sort.TwinStatusSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code twin_status_search}) themselves — used by
 * the management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class TwinStatusSearchConfigSearchService extends EntitySearchService<TwinStatusSearchConfigSearch, TwinStatusSearchEntity, TwinStatusSearchConfigSortField, TwinStatusSearchConfigGroupField> {
    private final TwinStatusSearchRepository twinStatusSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinStatusSearchEntity> jpaSpecificationExecutor() {
        return twinStatusSearchRepository;
    }

    @Override
    public TwinStatusSearchConfigSearch newSearch() {
        return new TwinStatusSearchConfigSearch();
    }

    @Override
    protected TwinStatusSearchEntity newEntity() {
        return new TwinStatusSearchEntity();
    }

    @Override
    protected Class<TwinStatusSearchEntity> entityClass() {
        return TwinStatusSearchEntity.class;
    }

    @Override
    public Specification<TwinStatusSearchEntity> createFilterSpecification(TwinStatusSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, TwinStatusSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinStatusSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinStatusSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinStatusSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinStatusSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinStatusSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinStatusSearchEntity.Fields.statusSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinStatusSearchEntity.Fields.statusSorterFeaturerId)
        );
    }

    @Override
    protected TwinStatusSearchConfigSortField defaultSortField() {
        return TwinStatusSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinStatusSearchEntity> createSortSpecification(TwinStatusSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinStatusSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinStatusSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinStatusSearchEntity.Fields.statusSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(TwinStatusSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> TwinStatusSearchEntity.Fields.forceSorting;
            case sorterFeaturerId -> TwinStatusSearchEntity.Fields.statusSorterFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(TwinStatusSearchEntity entity, TwinStatusSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case sorterFeaturerId -> entity.setStatusSorterFeaturerId((Integer) o);
        }
    }
}
