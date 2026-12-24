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
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.dao.search.TwinSearchAliasRepository;
import org.twins.core.domain.searchconfig.TwinSearchAliasSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchAliasSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinSearchAliasSearchService extends EntitySearchService<TwinSearchAliasSearch, TwinSearchAliasEntity, TwinSearchAliasSortField, Void> {
    private final TwinSearchAliasRepository twinSearchAliasRepository;

    @Override
    public JpaSpecificationExecutor<TwinSearchAliasEntity> jpaSpecificationExecutor() {
        return twinSearchAliasRepository;
    }

    @Override
    public TwinSearchAliasSearch newSearch() {
        return new TwinSearchAliasSearch();
    }

    @Override
    protected TwinSearchAliasEntity newEntity() {
        return new TwinSearchAliasEntity();
    }

    @Override
    protected Class<TwinSearchAliasEntity> entityClass() {
        return TwinSearchAliasEntity.class;
    }

    @Override
    public Specification<TwinSearchAliasEntity> createFilterSpecification(TwinSearchAliasSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, TwinSearchAliasEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinSearchAliasEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinSearchAliasEntity.Fields.id),
                checkFieldLikeIn(search.getAliasLikeList(), false, true, TwinSearchAliasEntity.Fields.alias),
                checkFieldLikeIn(search.getAliasNotLikeList(), true, true, TwinSearchAliasEntity.Fields.alias),
                checkIntegerIn(search.getTwinSearchDetectorFeaturerIdList(), false, TwinSearchAliasEntity.Fields.twinSearchDetectorFeaturerId),
                checkIntegerIn(search.getTwinSearchDetectorFeaturerIdExcludeList(), true, TwinSearchAliasEntity.Fields.twinSearchDetectorFeaturerId)
        );
    }

    @Override
    protected TwinSearchAliasSortField defaultSortField() {
        return TwinSearchAliasSortField.alias;
    }

    @Override
    public Specification<TwinSearchAliasEntity> createSortSpecification(TwinSearchAliasSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case alias -> toSortSpecification(ascending, TwinSearchAliasEntity.Fields.alias);
            case twinSearchDetectorFeaturerId -> toSortSpecification(ascending, TwinSearchAliasEntity.Fields.twinSearchDetectorFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin search alias
        return null;
    }

    @Override
    public void mapGroupedField(TwinSearchAliasEntity entity, Void field, Object o) {
        // grouping is not supported for twin search alias
    }
}
