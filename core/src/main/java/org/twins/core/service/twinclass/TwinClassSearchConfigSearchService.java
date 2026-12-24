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
import org.twins.core.dao.twinclass.TwinClassSearchRepository;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassSearchConfigSearchService extends EntitySearchService<TwinClassSearchConfigSearch, TwinClassSearchEntity, TwinClassSearchConfigSortField, Void> {
    private final TwinClassSearchRepository twinClassSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinClassSearchEntity> jpaSpecificationExecutor() {
        return twinClassSearchRepository;
    }

    @Override
    public TwinClassSearchConfigSearch newSearch() {
        return new TwinClassSearchConfigSearch();
    }

    @Override
    protected TwinClassSearchEntity newEntity() {
        return new TwinClassSearchEntity();
    }

    @Override
    protected Class<TwinClassSearchEntity> entityClass() {
        return TwinClassSearchEntity.class;
    }

    @Override
    public Specification<TwinClassSearchEntity> createFilterSpecification(TwinClassSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, TwinClassSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinClassSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinClassSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinClassSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinClassSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinClassSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinClassSearchEntity.Fields.classSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinClassSearchEntity.Fields.classSorterFeaturerId)
        );
    }

    @Override
    protected TwinClassSearchConfigSortField defaultSortField() {
        return TwinClassSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinClassSearchEntity> createSortSpecification(TwinClassSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinClassSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinClassSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinClassSearchEntity.Fields.classSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin class search config
        return null;
    }

    @Override
    public void mapGroupedField(TwinClassSearchEntity entity, Void field, Object o) {
        // grouping is not supported for twin class search config
    }
}
