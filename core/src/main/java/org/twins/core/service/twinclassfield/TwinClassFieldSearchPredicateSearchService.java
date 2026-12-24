package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassFieldSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassFieldSearchPredicateSearchService extends EntitySearchService<TwinClassFieldSearchPredicateSearch, TwinClassFieldSearchPredicateEntity, TwinClassFieldSearchPredicateSortField, Void> {
    private final TwinClassFieldSearchPredicateRepository twinClassFieldSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<TwinClassFieldSearchPredicateEntity> jpaSpecificationExecutor() {
        return twinClassFieldSearchPredicateRepository;
    }

    @Override
    public TwinClassFieldSearchPredicateSearch newSearch() {
        return new TwinClassFieldSearchPredicateSearch();
    }

    @Override
    protected TwinClassFieldSearchPredicateEntity newEntity() {
        return new TwinClassFieldSearchPredicateEntity();
    }

    @Override
    protected Class<TwinClassFieldSearchPredicateEntity> entityClass() {
        return TwinClassFieldSearchPredicateEntity.class;
    }

    @Override
    public Specification<TwinClassFieldSearchPredicateEntity> createFilterSpecification(TwinClassFieldSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its twin class field search config (own domain + system rows)
                checkUuid(domainId, false, true, TwinClassFieldSearchPredicateEntity.Fields.twinClassFieldSearchSpecOnly, TwinClassFieldSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinClassFieldSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinClassFieldSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, TwinClassFieldSearchPredicateEntity.Fields.twinClassFieldSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, TwinClassFieldSearchPredicateEntity.Fields.twinClassFieldSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, TwinClassFieldSearchPredicateEntity.Fields.fieldFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, TwinClassFieldSearchPredicateEntity.Fields.fieldFinderFeaturerId)
        );
    }

    @Override
    protected TwinClassFieldSearchPredicateSortField defaultSortField() {
        return TwinClassFieldSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<TwinClassFieldSearchPredicateEntity> createSortSpecification(TwinClassFieldSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, TwinClassFieldSearchPredicateEntity.Fields.twinClassFieldSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, TwinClassFieldSearchPredicateEntity.Fields.fieldFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin class field search predicate
        return null;
    }

    @Override
    public void mapGroupedField(TwinClassFieldSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for twin class field search predicate
    }
}
