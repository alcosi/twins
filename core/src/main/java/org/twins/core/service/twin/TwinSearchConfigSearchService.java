package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchRepository;
import org.twins.core.domain.twin.TwinSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchConfigGroupField;
import org.twins.core.enums.sort.TwinSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code twin_search}) themselves — used by the
 * management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class TwinSearchConfigSearchService extends EntitySearchService<TwinSearchConfigSearch, TwinSearchEntity, TwinSearchConfigSortField, TwinSearchConfigGroupField> {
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
    public Specification<TwinSearchEntity> createFilterSpecification(TwinSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, TwinSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinSearchEntity.Fields.name),
                checkFieldLikeIn(search.getDescriptionLikeList(), false, true, TwinSearchEntity.Fields.description),
                checkFieldLikeIn(search.getDescriptionNotLikeList(), true, true, TwinSearchEntity.Fields.description),
                checkTernary(search.getForceSorting(), TwinSearchEntity.Fields.forceSorting),
                checkUuidIn(search.getPermissionIdList(), false, false, TwinSearchEntity.Fields.permissionId),
                checkUuidIn(search.getPermissionIdExcludeList(), true, false, TwinSearchEntity.Fields.permissionId),
                checkUuidIn(search.getTwinSearchAliasIdList(), false, false, TwinSearchEntity.Fields.twinSearchAliasId),
                checkUuidIn(search.getTwinSearchAliasIdExcludeList(), true, false, TwinSearchEntity.Fields.twinSearchAliasId),
                checkUuidIn(search.getHeadTwinSearchIdList(), false, false, TwinSearchEntity.Fields.headTwinSearchId),
                checkUuidIn(search.getHeadTwinSearchIdExcludeList(), true, false, TwinSearchEntity.Fields.headTwinSearchId),
                checkIntegerIn(search.getExecutorFeaturerIdList(), false, TwinSearchEntity.Fields.twinSearchExecutorFeaturerId),
                checkIntegerIn(search.getExecutorFeaturerIdExcludeList(), true, TwinSearchEntity.Fields.twinSearchExecutorFeaturerId),
                checkFieldLocalDateTimeBetween(search.getCreatedAt(), TwinSearchEntity.Fields.createdAt)
        );
    }

    @Override
    protected TwinSearchConfigSortField defaultSortField() {
        return TwinSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinSearchEntity> createSortSpecification(TwinSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinSearchEntity.Fields.name);
            case description -> toSortSpecification(ascending, TwinSearchEntity.Fields.description);
            case createdAt -> toSortSpecification(ascending, TwinSearchEntity.Fields.createdAt);
            case forceSorting -> toSortSpecification(ascending, TwinSearchEntity.Fields.forceSorting);
            case permissionId -> toSortSpecification(ascending, TwinSearchEntity.Fields.permissionId);
            case twinSearchAliasId -> toSortSpecification(ascending, TwinSearchEntity.Fields.twinSearchAliasId);
            case headTwinSearchId -> toSortSpecification(ascending, TwinSearchEntity.Fields.headTwinSearchId);
            case executorFeaturerId -> toSortSpecification(ascending, TwinSearchEntity.Fields.twinSearchExecutorFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(TwinSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> TwinSearchEntity.Fields.forceSorting;
            case permissionId -> TwinSearchEntity.Fields.permissionId;
            case twinSearchAliasId -> TwinSearchEntity.Fields.twinSearchAliasId;
            case headTwinSearchId -> TwinSearchEntity.Fields.headTwinSearchId;
            case executorFeaturerId -> TwinSearchEntity.Fields.twinSearchExecutorFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(TwinSearchEntity entity, TwinSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case permissionId -> entity.setPermissionId((UUID) o);
            case twinSearchAliasId -> entity.setTwinSearchAliasId((UUID) o);
            case headTwinSearchId -> entity.setHeadTwinSearchId((UUID) o);
            case executorFeaturerId -> entity.setTwinSearchExecutorFeaturerId((Integer) o);
        }
    }
}
