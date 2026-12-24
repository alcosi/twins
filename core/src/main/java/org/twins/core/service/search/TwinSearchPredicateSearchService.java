package org.twins.core.service.search;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.dao.search.TwinSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinSearchPredicateSearchService extends EntitySearchService<TwinSearchPredicateSearch, TwinSearchPredicateEntity, TwinSearchPredicateSortField, Void> {
    private final TwinSearchPredicateRepository twinSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<TwinSearchPredicateEntity> jpaSpecificationExecutor() {
        return twinSearchPredicateRepository;
    }

    @Override
    public TwinSearchPredicateSearch newSearch() {
        return new TwinSearchPredicateSearch();
    }

    @Override
    protected TwinSearchPredicateEntity newEntity() {
        return new TwinSearchPredicateEntity();
    }

    @Override
    protected Class<TwinSearchPredicateEntity> entityClass() {
        return TwinSearchPredicateEntity.class;
    }

    @Override
    public Specification<TwinSearchPredicateEntity> createFilterSpecification(TwinSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its twin search config (own domain + system rows)
                checkUuid(domainId, false, true, TwinSearchPredicateEntity.Fields.searchSpecOnly, TwinSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, TwinSearchPredicateEntity.Fields.twinSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, TwinSearchPredicateEntity.Fields.twinSearchId),
                checkFieldLikeIn(search.getDescriptionLikeList(), false, true, TwinSearchPredicateEntity.Fields.description),
                checkFieldLikeIn(search.getDescriptionNotLikeList(), true, true, TwinSearchPredicateEntity.Fields.description),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, TwinSearchPredicateEntity.Fields.twinFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, TwinSearchPredicateEntity.Fields.twinFinderFeaturerId)
        );
    }

    @Override
    protected TwinSearchPredicateSortField defaultSortField() {
        return TwinSearchPredicateSortField.description;
    }

    @Override
    public Specification<TwinSearchPredicateEntity> createSortSpecification(TwinSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, TwinSearchPredicateEntity.Fields.twinSearchId);
            case description -> toSortSpecification(ascending, TwinSearchPredicateEntity.Fields.description);
            case finderFeaturerId -> toSortSpecification(ascending, TwinSearchPredicateEntity.Fields.twinFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin search predicate
        return null;
    }

    @Override
    public void mapGroupedField(TwinSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for twin search predicate
    }
}
