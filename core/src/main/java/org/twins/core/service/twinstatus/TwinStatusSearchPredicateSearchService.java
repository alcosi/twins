package org.twins.core.service.twinstatus;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinStatusSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinStatusSearchPredicateSearchService extends EntitySearchService<TwinStatusSearchPredicateSearch, TwinStatusSearchPredicateEntity, TwinStatusSearchPredicateSortField, Void> {
    private final TwinStatusSearchPredicateRepository twinStatusSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<TwinStatusSearchPredicateEntity> jpaSpecificationExecutor() {
        return twinStatusSearchPredicateRepository;
    }

    @Override
    public TwinStatusSearchPredicateSearch newSearch() {
        return new TwinStatusSearchPredicateSearch();
    }

    @Override
    protected TwinStatusSearchPredicateEntity newEntity() {
        return new TwinStatusSearchPredicateEntity();
    }

    @Override
    protected Class<TwinStatusSearchPredicateEntity> entityClass() {
        return TwinStatusSearchPredicateEntity.class;
    }

    @Override
    public Specification<TwinStatusSearchPredicateEntity> createFilterSpecification(TwinStatusSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its twin status search config (own domain + system rows)
                checkUuid(domainId, false, true, TwinStatusSearchPredicateEntity.Fields.twinStatusSearchSpecOnly, TwinStatusSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinStatusSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinStatusSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, TwinStatusSearchPredicateEntity.Fields.twinStatusSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, TwinStatusSearchPredicateEntity.Fields.twinStatusSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, TwinStatusSearchPredicateEntity.Fields.statusFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, TwinStatusSearchPredicateEntity.Fields.statusFinderFeaturerId)
        );
    }

    @Override
    protected TwinStatusSearchPredicateSortField defaultSortField() {
        return TwinStatusSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<TwinStatusSearchPredicateEntity> createSortSpecification(TwinStatusSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, TwinStatusSearchPredicateEntity.Fields.twinStatusSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, TwinStatusSearchPredicateEntity.Fields.statusFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin status search predicate
        return null;
    }

    @Override
    public void mapGroupedField(TwinStatusSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for twin status search predicate
    }
}
