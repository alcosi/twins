package org.twins.core.service.worklog;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.dao.worklog.WorklogSearchRepository;
import org.twins.core.domain.searchconfig.WorklogSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.WorklogSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class WorklogSearchConfigSearchService extends EntitySearchService<WorklogSearchConfigSearch, WorklogSearchEntity, WorklogSearchConfigSortField, Void> {
    private final WorklogSearchRepository worklogSearchRepository;

    @Override
    public JpaSpecificationExecutor<WorklogSearchEntity> jpaSpecificationExecutor() {
        return worklogSearchRepository;
    }

    @Override
    public WorklogSearchConfigSearch newSearch() {
        return new WorklogSearchConfigSearch();
    }

    @Override
    protected WorklogSearchEntity newEntity() {
        return new WorklogSearchEntity();
    }

    @Override
    protected Class<WorklogSearchEntity> entityClass() {
        return WorklogSearchEntity.class;
    }

    @Override
    public Specification<WorklogSearchEntity> createFilterSpecification(WorklogSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, WorklogSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, WorklogSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, WorklogSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, WorklogSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, WorklogSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), WorklogSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, WorklogSearchEntity.Fields.worklogSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, WorklogSearchEntity.Fields.worklogSorterFeaturerId)
        );
    }

    @Override
    protected WorklogSearchConfigSortField defaultSortField() {
        return WorklogSearchConfigSortField.name;
    }

    @Override
    public Specification<WorklogSearchEntity> createSortSpecification(WorklogSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, WorklogSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, WorklogSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, WorklogSearchEntity.Fields.worklogSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for worklog search config
        return null;
    }

    @Override
    public void mapGroupedField(WorklogSearchEntity entity, Void field, Object o) {
        // grouping is not supported for worklog search config
    }
}
