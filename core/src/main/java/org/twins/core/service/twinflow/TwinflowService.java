package org.twins.core.service.twinflow;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.CacheEvictCollector;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.CacheUtils;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.KitUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.TypedParameterTwins;
import org.twins.core.dao.domain.DomainEntity;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twin.TwinStatusTriggerRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassRepository;
import org.twins.core.dao.twinflow.*;
import org.twins.core.domain.ApiUser;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.enums.status.StatusType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.TwinChangesService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinstatus.TwinStatusService;
import org.twins.core.service.twintrigger.TwinTriggerService;
import org.twins.core.service.user.UserService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinflowService extends EntitySecureFindServiceImpl<TwinflowEntity> {
    private final TwinflowRepository twinflowRepository;
    private final TwinflowSchemaRepository twinflowSchemaRepository;
    private final TwinflowSchemaMapRepository twinflowSchemaMapRepository;
    private final TwinStatusTriggerRepository twinStatusTriggerRepository;
    private final TwinClassService twinClassService;
    private final TwinStatusService twinStatusService;
    private final I18nService i18nService;
    private final FeaturerService featurerService;
    private final TwinChangesService twinChangesService;
    @Lazy
    private final TwinTriggerService twinTriggerService;
    @Lazy
    private final AuthService authService;
    @Lazy
    private final TwinService twinService;
    @Lazy
    private final UserService userService;
    @Autowired
    private CacheManager cacheManager;

    @Override
    public CrudRepository<TwinflowEntity, UUID> entityRepository() {
        return twinflowRepository;
    }

    @Override
    public Function<TwinflowEntity, UUID> entityGetIdFunction() {
        return TwinflowEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinflowEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        loadTwinClass(entity);
        return twinClassService.isEntityReadDenied(entity.getTwinClass(), readPermissionCheckMode);
    }

    @Override
    protected void beforeReadChecks(Kit<TwinflowEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        if (EntitySmartService.ReadPermissionCheckMode.none == permissionCheckMode)
            return;
        // one bulk twin class load for the whole batch: the per-entity isEntityReadDenied then hits the
        // already-loaded shortcut in loadTwinClass instead of one query per twinflow (N+1)
        loadTwinClass(entities.getCollection());
    }

    @Override
    public boolean validateEntity(TwinflowEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinClassId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty twinClassId");
        if (entity.getInitialTwinStatusId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty initialTwinStatusId");

        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getTwinClass() == null || !entity.getTwinClass().getId().equals(entity.getTwinClassId()))
                    entity.setTwinClass(twinClassService.findEntitySafe(entity.getTwinClassId()));
                if (entity.getInitialTwinStatus() == null || !entity.getInitialTwinStatus().getId().equals(entity.getInitialTwinStatusId()))
                    entity.setInitialTwinStatus(twinStatusService.findEntitySafe(entity.getInitialTwinStatusId()));
            default:
                if (entity.getTwinClass() == null)
                    entity.setTwinClass(twinClassService.findEntitySafe(entity.getTwinClassId()));
                if (entity.getInitialTwinStatus() == null)
                    entity.setInitialTwinStatus(twinStatusService.findEntitySafe(entity.getInitialTwinStatusId()));
                if (!twinClassService.isInstanceOf(entity.getTwinClass(), entity.getInitialTwinStatus().getTwinClassId()))
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " incorrect initialTwinStatusId[" + entity.getInitialTwinStatusId() + "]");
        }
        return true;
    }

    public UUID checkTwinflowSchemaAllowed(UUID domainId, UUID businessAccountId, UUID twinFlowsSchemaId) throws ServiceException {
        Optional<TwinflowSchemaEntity> permissionSchemaEntity = twinflowSchemaRepository.findById(twinFlowsSchemaId);
        if (permissionSchemaEntity.isEmpty())
            throw new ServiceException(ErrorCodeTwins.UUID_UNKNOWN, "unknown twinFlowsSchemaId[" + twinFlowsSchemaId + "]");
        if (!permissionSchemaEntity.get().getDomainId().equals(domainId))
            throw new ServiceException(ErrorCodeTwins.TWINFLOW_SCHEMA_NOT_ALLOWED, "twinFlowsSchemaId[" + twinFlowsSchemaId + "] is not allows in domain[" + domainId + "]");
        if (permissionSchemaEntity.get().getBusinessAccountId() != null && !permissionSchemaEntity.get().getBusinessAccountId().equals(businessAccountId))
            throw new ServiceException(ErrorCodeTwins.TWINFLOW_SCHEMA_NOT_ALLOWED, "twinFlowsSchemaId[" + twinFlowsSchemaId + "] is not allows in businessAccount[" + businessAccountId + "]");
        return twinFlowsSchemaId;
    }

    public TwinflowEntity loadTwinflow(TwinEntity twinEntity) throws ServiceException {
        if (twinEntity.getTwinflow() != null)
            return twinEntity.getTwinflow();
        ApiUser apiUser = authService.getApiUser();
        TwinflowEntity twinflowEntity = twinflowRepository.twinflowDetect(
                apiUser.getDomainId(),
                TypedParameterTwins.uuidNullable(apiUser.getBusinessAccountId()),
                TypedParameterTwins.uuidNullable(getTwinflowSchemaSpaceId(twinEntity)),
                TypedParameterTwins.uuidNullable(twinEntity.getTwinClassId()));
        if (twinflowEntity == null)
            throw new ServiceException(ErrorCodeTwins.TWINFLOW_SCHEMA_NOT_CONFIGURED, "Twinflow is not configured for twinClass[" + twinEntity.getTwinClassId() + "]");
        twinEntity.setTwinflow(twinflowEntity);
        return twinflowEntity;
    }

    private UUID getTwinflowSchemaSpaceId(TwinEntity twinEntity) throws ServiceException {
        if (twinEntity.getTwinflowSchemaSpaceId() != null)
            return twinEntity.getTwinflowSchemaSpaceId();
        //looks like new twin creation
        twinService.loadHead(twinEntity);
        if (twinEntity.getHeadTwin() != null)
            return twinEntity.getHeadTwin().getTwinflowSchemaSpaceId();
        return null;
    }

    public void loadTwinflow(Collection<TwinEntity> twinEntityList) throws ServiceException {
        Kit<TwinEntity, UUID> needLoad = new Kit<>(TwinEntity::getId);
        for (TwinEntity twinEntity : twinEntityList) {
            if (twinEntity.getTwinflow() != null)
                continue;
            needLoad.add(twinEntity);
        }
        if (KitUtils.isEmpty(needLoad))
            return;
        ApiUser apiUser = authService.getApiUser();
        List<Object[]> twinflowList = twinflowRepository.twinflowsDetect(apiUser.getDomainId(), TypedParameterTwins.uuidNullable(apiUser.getBusinessAccountId()), needLoad.getIdSet());
        Map<String, TwinflowEntity> twinflowMap = new HashMap<>();
        for (Object[] dbRow : twinflowList) {
            twinflowMap.put((String) dbRow[0], (TwinflowEntity) dbRow[1]);
        }
        TwinflowEntity twinflowEntity = null;
        // batch load runtime relations before validation to avoid per-entity queries in validateEntity
        Collection<TwinflowEntity> detectedTwinflows = twinflowMap.values();
        loadTwinClass(detectedTwinflows);
        loadInitialTwinStatus(detectedTwinflows);
        for (TwinEntity twinEntity : needLoad) {
            //twinflow can be inherited from extended class, that is why twin.getTwinClassId is not always equal to twinflow.twinClassId here
            twinflowEntity = twinflowMap.get(twinEntity.getTwinClassId().toString() + (twinEntity.getTwinflowSchemaSpaceId() != null ? twinEntity.getTwinflowSchemaSpaceId() : ""));
            if (twinflowEntity == null)
                throw new ServiceException(ErrorCodeTwins.TWINFLOW_SCHEMA_NOT_CONFIGURED, twinEntity.logNormal() + " can not detect twinflow");
            twinEntity.setTwinflow(validateEntityAndThrow(twinflowEntity, EntitySmartService.EntityValidateMode.afterRead));
        }
    }

    public void loadTwinflows(TwinClassEntity twinClass) {
        loadTwinflows(Collections.singletonList(twinClass));
    }

    public void loadTwinflows(List<TwinClassEntity> twinClasses) {
        Kit<TwinClassEntity, UUID> needLoad = null;
        Set<UUID> extendsClassesSet = null;
        for (TwinClassEntity twinClassEntity : twinClasses) {
            if (twinClassEntity.getTwinflowKit() != null)
                continue;
            needLoad = Kit.safeAdd(needLoad, TwinClassEntity::getId, twinClassEntity);
            twinClassEntity.setTwinflowKit(new Kit<>(TwinflowEntity::getId));
            if (twinClassEntity.getExtendedClassIdSet().size() > 1)
                extendsClassesSet = CollectionUtils.safeAdd(extendsClassesSet, twinClassEntity.getExtendedClassIdSetExcludeCurrent());
        }
        if (KitUtils.isEmpty(needLoad))
            return;
        if (CollectionUtils.isEmpty(extendsClassesSet))
            extendsClassesSet = Collections.emptySet();

        List<TwinflowEntity> loaded = twinflowRepository.findByTwinClassIdInInheritable(needLoad.getIdSet(), extendsClassesSet);
        if (CollectionUtils.isEmpty(loaded))
            return;

        KitGrouped<TwinflowEntity, UUID, UUID> twinflows = new KitGrouped<>(loaded, TwinflowEntity::getId, TwinflowEntity::getTwinClassId);
        for (var twinClassEntity : needLoad) {
            for (UUID extendsTwinClassId : twinClassEntity.getExtendedClassIdSet()) {
                var currentClassTwinflows = twinflows.getGrouped(extendsTwinClassId);
                if (currentClassTwinflows == null)
                    continue;
                if (extendsTwinClassId.equals(twinClassEntity.getId())) {
                    twinClassEntity.getTwinflowKit().addAll(currentClassTwinflows);
                    continue;
                }
                for (var twinflowInherited : currentClassTwinflows) {
                    if (Boolean.TRUE.equals(twinflowInherited.getInheritable()))
                        twinClassEntity.getTwinflowKit().add(twinflowInherited);
                }
            }
        }
    }

    public void forceDeleteSchemas(UUID businessAccountId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        UUID domainId = apiUser.getDomainId();

        List<UUID> schemasToDelete = twinflowRepository.findAllByBusinessAccountIdAndDomainId(businessAccountId, domainId);
        entitySmartService.deleteAllAndLog(schemasToDelete, twinflowRepository);
    }

    @Transactional(rollbackFor = Throwable.class)
    public TwinflowEntity createTwinflow(TwinClassEntity twinClassEntity, TwinStatusEntity twinStatusEntity) throws ServiceException {
        if (!twinClassService.isStatusAllowedForTwinClass(twinClassEntity, twinStatusEntity.getId()))
            throw new ServiceException(ErrorCodeTwins.TWINFLOW_INIT_STATUS_INCORRECT, twinStatusEntity.logShort() + " is not allowed for " + twinClassEntity.logShort());
        String twinflowName = "Default " + twinClassEntity.getKey() + " twinflow";
        TwinflowEntity twinflowEntity = new TwinflowEntity()
                .setTwinClassId(twinClassEntity.getId())
                .setNameI18NId(i18nService.createI18nAndDefaultTranslation(I18nType.TWINFLOW_NAME, twinflowName).getId())
                .setDescriptionI18NId(i18nService.createI18nAndDefaultTranslation(I18nType.TWINFLOW_DESCRIPTION, twinflowName).getId())
                .setInitialTwinStatusId(twinStatusEntity.getId())
                .setCreatedAt(Timestamp.from(Instant.now()))
                .setCreatedByUserId(SystemIds.User.SYSTEM);
        return saveSafe(twinflowEntity);
    }

    @Transactional(rollbackFor = Throwable.class)
    public TwinflowEntity createTwinflow(TwinflowEntity twinflowEntity, I18nEntity nameI18n, I18nEntity descriptionI18n) throws ServiceException {
        if (!twinClassService.isStatusAllowedForTwinClass(twinflowEntity.getTwinClassId(), twinflowEntity.getInitialTwinStatusId()))
            throw new ServiceException(ErrorCodeTwins.TWINFLOW_INIT_STATUS_INCORRECT, "status[" + twinflowEntity.getInitialTwinStatusId() + "] is not allowed for twinClass[" + twinflowEntity.getTwinClassId() + "]");

        ApiUser apiUser = authService.getApiUser();
        twinflowEntity
                .setNameI18NId(i18nService.createI18nAndTranslations(I18nType.TWINFLOW_NAME, nameI18n).getId())
                .setDescriptionI18NId(i18nService.createI18nAndTranslations(I18nType.TWINFLOW_DESCRIPTION, descriptionI18n).getId())
                .setCreatedAt(Timestamp.from(Instant.now()))
                .setCreatedByUserId(apiUser.getUserId());
        if (twinflowEntity.getInheritable() == null) {
            twinflowEntity.setInheritable(true);
        }
        return saveSafe(twinflowEntity);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinflowEntity> createTwinflows(List<TwinflowEntity> twinflowEntities, List<I18nEntity> namesI18n, List<I18nEntity> descriptionsI18n) throws ServiceException {
        List<TwinflowEntity> created = new ArrayList<>(twinflowEntities.size());
        for (int i = 0; i < twinflowEntities.size(); i++)
            created.add(createTwinflow(twinflowEntities.get(i), namesI18n.get(i), descriptionsI18n.get(i)));
        return created;
    }

    @Transactional
    public TwinflowSchemaMapEntity registerTwinflow(TwinflowEntity twinflowEntity, DomainEntity domainEntity, TwinClassEntity twinClassEntity) throws ServiceException {
        TwinflowSchemaMapEntity twinflowSchemaMapEntity = new TwinflowSchemaMapEntity()
                .setTwinflowSchemaId(domainEntity.getTwinflowSchemaId())
                .setTwinClassId(twinClassEntity.getId())
                .setTwinflowId(twinflowEntity.getId())
                .setTwinflow(twinflowEntity);
        return entitySmartService.save(twinflowSchemaMapEntity, twinflowSchemaMapRepository, EntitySmartService.SaveMode.saveAndThrowOnException);
    }

    @Transactional(rollbackFor = Throwable.class)
    public TwinflowEntity updateTwinflow(TwinflowEntity twinflowEntity, I18nEntity nameI18n, I18nEntity descriptionI18n) throws ServiceException {
        TwinflowEntity dbTwinflowEntity = findEntitySafe(twinflowEntity.getId());
        ChangesHelper changesHelper = new ChangesHelper();
        i18nService.updateI18nFieldForEntity(nameI18n, I18nType.TWINFLOW_NAME, dbTwinflowEntity, TwinflowEntity::getNameI18NId, TwinflowEntity::setNameI18NId, TwinflowEntity.Fields.nameI18NId, changesHelper);
        i18nService.updateI18nFieldForEntity(descriptionI18n, I18nType.TWINFLOW_DESCRIPTION, dbTwinflowEntity, TwinflowEntity::getDescriptionI18NId, TwinflowEntity::setDescriptionI18NId, TwinflowEntity.Fields.descriptionI18NId, changesHelper);
        updateTwinflowInitStatus(dbTwinflowEntity, twinflowEntity.getInitialTwinStatusId(), changesHelper);
        updateEntityFieldByValue(twinflowEntity.getInheritable(), dbTwinflowEntity,
                TwinflowEntity::getInheritable, TwinflowEntity::setInheritable, TwinflowEntity.Fields.inheritable, changesHelper);
        dbTwinflowEntity = updateSafe(dbTwinflowEntity, changesHelper);
        if (changesHelper.hasChanges()) {
            CacheEvictCollector cacheEvictCollector = new CacheEvictCollector();
            cacheEvictCollector
                    .add(dbTwinflowEntity.getTwinClassId(), TwinClassRepository.CACHE_TWIN_CLASS_BY_ID)
                    .add(dbTwinflowEntity.getTwinClassId() ,TwinClassEntity.class.getSimpleName());
            CacheUtils.evictCache(cacheManager, cacheEvictCollector);
        }
        return dbTwinflowEntity;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinflowEntity> updateTwinflows(List<TwinflowEntity> twinflowEntities, List<I18nEntity> namesI18n, List<I18nEntity> descriptionsI18n) throws ServiceException {
        List<TwinflowEntity> updated = new ArrayList<>(twinflowEntities.size());
        for (int i = 0; i < twinflowEntities.size(); i++)
            updated.add(updateTwinflow(twinflowEntities.get(i), namesI18n.get(i), descriptionsI18n.get(i)));
        return updated;
    }

    public void updateTwinflowInitStatus(TwinflowEntity dbTwinflowEntity, UUID initStatusId, ChangesHelper changesHelper) throws ServiceException {
        if (!changesHelper.isChanged(TwinflowEntity.Fields.initialTwinStatusId, dbTwinflowEntity.getInitialTwinStatusId(), initStatusId))
            return;
        loadTwinClass(dbTwinflowEntity);
        if (!twinClassService.isStatusAllowedForTwinClass(dbTwinflowEntity.getTwinClass(), initStatusId))
            throw new ServiceException(ErrorCodeTwins.TWINFLOW_INIT_STATUS_INCORRECT, "status[" + initStatusId + "] is not allowed for twinClass[" + dbTwinflowEntity.getTwinClassId() + "]");
        dbTwinflowEntity.setInitialTwinStatusId(initStatusId);
    }

    public TwinStatusEntity getInitSketchStatusSafe(TwinflowEntity twinflow) throws ServiceException {
        var sketchStatus = twinflow.getInitialSketchTwinStatusId(); //hope that getTwinClass is not null
        if (sketchStatus == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_STATUS_SKETCH_FORBIDDEN);
        }
        loadInitialSketchTwinStatus(twinflow);
        if (!twinflow.getInitialSketchTwinStatus().getType().equals(StatusType.SKETCH)) {
            throw new ServiceException(ErrorCodeTwins.TWIN_STATUS_INCORRECT, "configured status[{}] is not a sketch status", sketchStatus);
        }
        return twinflow.getInitialSketchTwinStatus();
    }

    public TwinflowEntity findByTwinClassId(UUID twinClassId) {
        List<TwinflowEntity> twinflows = twinflowRepository.findByTwinClassId(twinClassId);
        return twinflows.isEmpty() ? null : twinflows.getFirst();
    }

    public List<TwinflowEntity> findByTwinClassIdIn(Collection<UUID> twinClassIds) {
        return twinflowRepository.findByTwinClassIdIn(twinClassIds);
    }

    public List<TwinflowSchemaMapEntity> findTwinflowSchemaMapByTwinflowId(UUID twinflowId) {
        return twinflowSchemaMapRepository.findByTwinflowId(twinflowId);
    }

    public List<TwinflowSchemaMapEntity> findTwinflowSchemaMapByTwinflowIdIn(Collection<UUID> twinflowIds) {
        return twinflowSchemaMapRepository.findByTwinflowIdIn(twinflowIds);
    }

    public void loadCreatedByUser(TwinflowEntity entity) throws ServiceException {
        loadCreatedByUser(Collections.singletonList(entity));
    }

    public void loadCreatedByUser(Collection<TwinflowEntity> entities) throws ServiceException {
        userService.load(entities,
                TwinflowEntity::getCreatedByUserId,
                TwinflowEntity::getCreatedByUser,
                TwinflowEntity::setCreatedByUser);
    }

    public void loadTwinClass(TwinflowEntity src) throws ServiceException {
        if (src.getTwinClass() != null)
            return;
        loadTwinClass(Collections.singletonList(src));
    }

    public void loadTwinClass(Collection<TwinflowEntity> srcCollection) throws ServiceException {
        twinClassService.load(srcCollection,
                TwinflowEntity::getTwinClassId,
                TwinflowEntity::getTwinClass,
                TwinflowEntity::setTwinClass);
    }

    public void loadInitialTwinStatus(TwinflowEntity src) throws ServiceException {
        if (src.getInitialTwinStatus() != null)
            return;
        loadInitialTwinStatus(Collections.singletonList(src));
    }

    public void loadInitialTwinStatus(Collection<TwinflowEntity> srcCollection) throws ServiceException {
        twinStatusService.load(srcCollection,
                TwinflowEntity::getInitialTwinStatusId,
                TwinflowEntity::getInitialTwinStatus,
                TwinflowEntity::setInitialTwinStatus);
    }

    public void loadInitialSketchTwinStatus(TwinflowEntity src) throws ServiceException {
        if (src.getInitialSketchTwinStatus() != null)
            return;
        loadInitialSketchTwinStatus(Collections.singletonList(src));
    }

    public void loadInitialSketchTwinStatus(Collection<TwinflowEntity> srcCollection) throws ServiceException {
        twinStatusService.load(srcCollection,
                TwinflowEntity::getInitialSketchTwinStatusId,
                TwinflowEntity::getInitialSketchTwinStatus,
                TwinflowEntity::setInitialSketchTwinStatus);
    }

    public void loadStatuses(TwinflowEntity src) throws ServiceException {
        if (src.getInitialTwinStatus() != null && src.getInitialSketchTwinStatus() != null)
            return;
        loadStatuses(Collections.singletonList(src));
    }

    public void loadStatuses(Collection<TwinflowEntity> srcCollection) throws ServiceException {
        twinStatusService.load(srcCollection,
                new LoadedField<>(
                        TwinflowEntity::getInitialTwinStatusId,
                        TwinflowEntity::getInitialTwinStatus,
                        TwinflowEntity::setInitialTwinStatus),
                new LoadedField<>(
                        TwinflowEntity::getInitialSketchTwinStatusId,
                        TwinflowEntity::getInitialSketchTwinStatus,
                        TwinflowEntity::setInitialSketchTwinStatus)
                );
    }
}
