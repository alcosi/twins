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
import org.twins.core.dao.search.TwinSearchRepository;
import org.twins.core.domain.searchconfig.TwinSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinSearchConfigSearchService extends EntitySearchService<TwinSearchConfigSearch, TwinSearchEntity, TwinSearchConfigSortField, Void> {
    private final TwinSearchRepository twinSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinSearchEntity> jpaSpecificationExecutor() {
        return twinSearchRepository;
    }

    @Override
    public TwinSearchConfigSearch newSearch() {
        return new TwinSearchConfigSearch();
    }

    @Override
    protected TwinSearchEntity newEntity() {
        return new TwinSearchEntity();
    }

    @Override
    protected Class<TwinSearchEntity> entityClass() {
        return TwinSearchEntity.class;
    }

    @Override
    public Specification<TwinSearchEntity> createFilterSpecification(TwinSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, TwinSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinSearchEntity.Fields.name),
                checkFieldLikeIn(search.getDescriptionLikeList(), false, true, TwinSearchEntity.Fields.description),
                checkFieldLikeIn(search.getDescriptionNotLikeList(), true, true, TwinSearchEntity.Fields.description),
                checkUuidIn(search.getPermissionIdList(), false, false, TwinSearchEntity.Fields.permissionId),
                checkUuidIn(search.getPermissionIdExcludeList(), true, true, TwinSearchEntity.Fields.permissionId),
                checkUuidIn(search.getTwinSearchAliasIdList(), false, false, TwinSearchEntity.Fields.twinSearchAliasId),
                checkUuidIn(search.getTwinSearchAliasIdExcludeList(), true, true, TwinSearchEntity.Fields.twinSearchAliasId),
                checkTernary(search.getForceSorting(), TwinSearchEntity.Fields.forceSorting),
                checkUuidIn(search.getHeadTwinSearchIdList(), false, false, TwinSearchEntity.Fields.headTwinSearchId),
                checkUuidIn(search.getHeadTwinSearchIdExcludeList(), true, true, TwinSearchEntity.Fields.headTwinSearchId),
                checkIntegerIn(search.getTwinSearchExecutorFeaturerIdList(), false, TwinSearchEntity.Fields.twinSearchExecutorFeaturerId),
                checkIntegerIn(search.getTwinSearchExecutorFeaturerIdExcludeList(), true, TwinSearchEntity.Fields.twinSearchExecutorFeaturerId)
        );
    }

    @Override
    protected TwinSearchConfigSortField defaultSortField() {
        return TwinSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinSearchEntity> createSortSpecification(TwinSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinSearchEntity.Fields.name);
            case description -> toSortSpecification(ascending, TwinSearchEntity.Fields.description);
            case forceSorting -> toSortSpecification(ascending, TwinSearchEntity.Fields.forceSorting);
            case createdAt -> toSortSpecification(ascending, TwinSearchEntity.Fields.createdAt);
            case twinSearchExecutorFeaturerId -> toSortSpecification(ascending, TwinSearchEntity.Fields.twinSearchExecutorFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin search config
        return null;
    }

    @Override
    public void mapGroupedField(TwinSearchEntity entity, Void field, Object o) {
        // grouping is not supported for twin search config
    }
}
