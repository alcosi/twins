package org.twins.core.service.datalist;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateRepository;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class DataListOptionSearchPredicateSearchService extends EntitySearchService<DataListOptionSearchPredicateSearch, DataListOptionSearchPredicateEntity, DataListOptionSearchPredicateSortField, Void> {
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
    public Specification<DataListOptionSearchPredicateEntity> createFilterSpecification(DataListOptionSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its data list option search config (own domain + system rows)
                checkUuid(domainId, false, true, DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchSpecOnly, DataListOptionSearchEntity.Fields.domainId),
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
    public Specification<DataListOptionSearchPredicateEntity> createSortSpecification(DataListOptionSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, DataListOptionSearchPredicateEntity.Fields.dataListOptionSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for data list option search predicate
        return null;
    }

    @Override
    public void mapGroupedField(DataListOptionSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for data list option search predicate
    }
}
