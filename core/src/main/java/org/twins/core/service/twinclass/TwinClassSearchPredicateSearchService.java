package org.twins.core.service.twinclass;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassSearchPredicateSearchService extends EntitySearchService<TwinClassSearchPredicateSearch, TwinClassSearchPredicateEntity, TwinClassSearchPredicateSortField, Void> {
    private final TwinClassSearchPredicateRepository twinClassSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<TwinClassSearchPredicateEntity> jpaSpecificationExecutor() {
        return twinClassSearchPredicateRepository;
    }

    @Override
    public TwinClassSearchPredicateSearch newSearch() {
        return new TwinClassSearchPredicateSearch();
    }

    @Override
    protected TwinClassSearchPredicateEntity newEntity() {
        return new TwinClassSearchPredicateEntity();
    }

    @Override
    protected Class<TwinClassSearchPredicateEntity> entityClass() {
        return TwinClassSearchPredicateEntity.class;
    }

    @Override
    public Specification<TwinClassSearchPredicateEntity> createFilterSpecification(TwinClassSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its twin class search config (own domain + system rows)
                checkUuid(domainId, false, true, TwinClassSearchPredicateEntity.Fields.twinClassSearchSpecOnly, TwinClassSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinClassSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinClassSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, TwinClassSearchPredicateEntity.Fields.twinClassSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, TwinClassSearchPredicateEntity.Fields.twinClassSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, TwinClassSearchPredicateEntity.Fields.classFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, TwinClassSearchPredicateEntity.Fields.classFinderFeaturerId)
        );
    }

    @Override
    protected TwinClassSearchPredicateSortField defaultSortField() {
        return TwinClassSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<TwinClassSearchPredicateEntity> createSortSpecification(TwinClassSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, TwinClassSearchPredicateEntity.Fields.twinClassSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, TwinClassSearchPredicateEntity.Fields.classFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin class search predicate
        return null;
    }

    @Override
    public void mapGroupedField(TwinClassSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for twin class search predicate
    }
}
