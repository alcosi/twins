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
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateRepository;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionSearchPredicateGroupField;
import org.twins.core.enums.sort.DataListOptionSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over configured search predicate rows ({@code data_list_option_search_predicate}) — used by
 * the management API. Domain isolation goes through the parent search join and widens to global rows
 * ({@code domain_id IS NULL}), which are readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class DataListOptionSearchPredicateSearchService extends EntitySearchService<DataListOptionSearchPredicateSearch, DataListOptionSearchPredicateEntity, DataListOptionSearchPredicateSortField, DataListOptionSearchPredicateGroupField> {
    private final DataListOptionSearchPredicateRepository dataListOptionSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<DataListOptionSearchPredicateEntity> jpaSpecificationExecutor() {
        return dataListOptionSearchPredicateRepository;
    }

    @Override
    public DataListOptionSearchPredicateSearch newSearch() {
        return new DataListOptionSearchPredicateSearch();
    }

    @Override
    protected DataListOptionSearchPredicateEntity newEntity() {
        return new DataListOptionSearchPredicateEntity();
    }

    @Override
    protected Class<DataListOptionSearchPredicateEntity> entityClass() {
        return DataListOptionSearchPredicateEntity.class;
    }

    @Override
    public Specification<DataListOptionSearchPredicateEntity> createFilterSpecification(DataListOptionSearchPredicateSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchSpecOnly, DataListOptionSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, DataListOptionSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, DataListOptionSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId)
        );
    }

    @Override
    protected DataListOptionSearchPredicateSortField defaultSortField() {
        return DataListOptionSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<DataListOptionSearchPredicateEntity> createSortSpecification(DataListOptionSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(DataListOptionSearchPredicateGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case searchId -> DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchId;
            case finderFeaturerId -> DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(DataListOptionSearchPredicateEntity entity, DataListOptionSearchPredicateGroupField field, Object o) throws ServiceException {
        switch (field) {
            case searchId -> entity.setDataListOptionSearchId((UUID) o);
            case finderFeaturerId -> entity.setOptionFinderFeaturerId((Integer) o);
        }
    }
}
