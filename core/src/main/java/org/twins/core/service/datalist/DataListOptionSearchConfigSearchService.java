package org.twins.core.service.datalist;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchRepository;
import org.twins.core.domain.datalist.DataListOptionSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionSearchConfigGroupField;
import org.twins.core.enums.sort.DataListOptionSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code data_list_option_search}) themselves — used by
 * the management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class DataListOptionSearchConfigSearchService extends EntitySearchService<DataListOptionSearchConfigSearch, DataListOptionSearchEntity, DataListOptionSearchConfigSortField, DataListOptionSearchConfigGroupField> {
    private final DataListOptionSearchRepository dataListOptionSearchRepository;

    @Override
    public JpaSpecificationExecutor<DataListOptionSearchEntity> jpaSpecificationExecutor() {
        return dataListOptionSearchRepository;
    }

    @Override
    public DataListOptionSearchConfigSearch newSearch() {
        return new DataListOptionSearchConfigSearch();
    }

    @Override
    protected DataListOptionSearchEntity newEntity() {
        return new DataListOptionSearchEntity();
    }

    @Override
    protected Class<DataListOptionSearchEntity> entityClass() {
        return DataListOptionSearchEntity.class;
    }

    @Override
    public Specification<DataListOptionSearchEntity> createFilterSpecification(DataListOptionSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, DataListOptionSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, DataListOptionSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, DataListOptionSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, DataListOptionSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, DataListOptionSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), DataListOptionSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, DataListOptionSearchEntity.Fields.optionSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, DataListOptionSearchEntity.Fields.optionSorterFeaturerId)
        );
    }

    @Override
    protected DataListOptionSearchConfigSortField defaultSortField() {
        return DataListOptionSearchConfigSortField.name;
    }

    @Override
    public Specification<DataListOptionSearchEntity> createSortSpecification(DataListOptionSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, DataListOptionSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, DataListOptionSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, DataListOptionSearchEntity.Fields.optionSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(DataListOptionSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> DataListOptionSearchEntity.Fields.forceSorting;
            case sorterFeaturerId -> DataListOptionSearchEntity.Fields.optionSorterFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(DataListOptionSearchEntity entity, DataListOptionSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case sorterFeaturerId -> entity.setOptionSorterFeaturerId((Integer) o);
        }
    }
}
