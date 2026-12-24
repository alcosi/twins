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
import org.twins.core.dao.datalist.DataListOptionSearchRepository;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class DataListOptionSearchConfigSearchService extends EntitySearchService<DataListOptionSearchConfigSearch, DataListOptionSearchEntity, DataListOptionSearchConfigSortField, Void> {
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
    public Specification<DataListOptionSearchEntity> createFilterSpecification(DataListOptionSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, DataListOptionSearchEntity.Fields.domainId),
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
    public Specification<DataListOptionSearchEntity> createSortSpecification(DataListOptionSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, DataListOptionSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, DataListOptionSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, DataListOptionSearchEntity.Fields.optionSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for data list option search config
        return null;
    }

    @Override
    public void mapGroupedField(DataListOptionSearchEntity entity, Void field, Object o) {
        // grouping is not supported for data list option search config
    }
}
