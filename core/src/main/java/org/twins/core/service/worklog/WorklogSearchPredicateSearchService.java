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
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.dao.worklog.WorklogSearchPredicateRepository;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.WorklogSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class WorklogSearchPredicateSearchService extends EntitySearchService<WorklogSearchPredicateSearch, WorklogSearchPredicateEntity, WorklogSearchPredicateSortField, Void> {
    private final WorklogSearchPredicateRepository worklogSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<WorklogSearchPredicateEntity> jpaSpecificationExecutor() {
        return worklogSearchPredicateRepository;
    }

    @Override
    public WorklogSearchPredicateSearch newSearch() {
        return new WorklogSearchPredicateSearch();
    }

    @Override
    protected WorklogSearchPredicateEntity newEntity() {
        return new WorklogSearchPredicateEntity();
    }

    @Override
    protected Class<WorklogSearchPredicateEntity> entityClass() {
        return WorklogSearchPredicateEntity.class;
    }

    @Override
    public Specification<WorklogSearchPredicateEntity> createFilterSpecification(WorklogSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its worklog search config (own domain + system rows)
                checkUuid(domainId, false, true, WorklogSearchPredicateEntity.Fields.worklogSearchSpecOnly, WorklogSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, WorklogSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, WorklogSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, WorklogSearchPredicateEntity.Fields.worklogSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, WorklogSearchPredicateEntity.Fields.worklogSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, WorklogSearchPredicateEntity.Fields.worklogFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, WorklogSearchPredicateEntity.Fields.worklogFinderFeaturerId)
        );
    }

    @Override
    protected WorklogSearchPredicateSortField defaultSortField() {
        return WorklogSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<WorklogSearchPredicateEntity> createSortSpecification(WorklogSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, WorklogSearchPredicateEntity.Fields.worklogSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, WorklogSearchPredicateEntity.Fields.worklogFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for worklog search predicate
        return null;
    }

    @Override
    public void mapGroupedField(WorklogSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for worklog search predicate
    }
}
