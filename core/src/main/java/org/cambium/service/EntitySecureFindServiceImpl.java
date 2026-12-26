package org.cambium.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.PublicCloneable;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.DuplicateKeyMode;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.*;
import org.cambium.featurer.Featurer;
import org.cambium.featurer.FeaturerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.twins.core.domain.EntityCUD;
import org.twins.core.domain.usage.Usage;
import org.twins.core.domain.usage.UsageHolder;
import org.twins.core.domain.usage.UsageType;
import org.twins.core.enums.twin.LoadState;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.holder.EntityRequestCacheHolder;
import org.twins.core.service.auth.AuthService;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;

@Slf4j
public abstract class EntitySecureFindServiceImpl<T> implements EntitySecureFindService<T> {
    @Autowired
    public EntitySmartService entitySmartService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    protected AuthService authService;

    @Autowired
    protected FeaturerService featurerService;

    @PersistenceContext
    private EntityManager persistenceEntityManager;

    @Override
    public UUID checkId(UUID id, EntitySmartService.CheckMode checkMode) throws ServiceException {
        return entitySmartService.check(id, entityRepository(), checkMode);
    }

    public abstract CrudRepository<T, UUID> entityRepository();

    public abstract Function<T, UUID> entityGetIdFunction();

    public Optional<T> findByKey(String key) throws ServiceException {
        throw new ServiceException(ErrorCodeCommon.NOT_IMPLEMENTED, "Method findByKey is not implemented in service");
    }

    public T findEntity(UUID entityId,
                        EntitySmartService.FindMode findMode,
                        EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        return findEntity(entityId, findMode, permissionCheckMode, EntitySmartService.EntityValidateMode.afterRead);
    }

    @Override
    public T findEntity(UUID entityId,
                        EntitySmartService.FindMode findMode,
                        EntitySmartService.ReadPermissionCheckMode permissionCheckMode,
                        EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        T entity = entitySmartService.findById(entityId, entityRepository(), findMode);
        return checkResult(permissionCheckMode, entityValidateMode, entity);
    }

    @Override
    public T findEntity(String entityKey,
                        EntitySmartService.FindMode findMode,
                        EntitySmartService.ReadPermissionCheckMode permissionCheckMode,
                        EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        T entity = entitySmartService.checkOptional(findByKey(entityKey), entityKey, entityRepository(), findMode);
        return checkResult(permissionCheckMode, entityValidateMode, entity);
    }

    private T checkResult(EntitySmartService.ReadPermissionCheckMode permissionCheckMode, EntitySmartService.EntityValidateMode entityValidateMode, T entity) throws ServiceException {
        if (entity == null)
            return null;
        switch (permissionCheckMode) {
            case none:
                break;
            case ifDeniedThrows:
                if (isEntityReadDenied(entity, permissionCheckMode)) {
                    //normally detailed exception must be thrown from isEntityReadDenied method
                    EntitySmartService.entityReadDenied(permissionCheckMode, "read is denied for " + entity);
                }
                break;
            case ifDeniedLog:
                if (isEntityReadDenied(entity, permissionCheckMode)) {
                    //logging must be implemented in isEntityReadDenied method
                    return null;
                }
                break;
        }
        validateEntityAndThrow(entity, entityValidateMode);
        return entity;
    }

    @Override
    public Kit<T, UUID> findEntities(Collection<UUID> entityIds,
                                     EntitySmartService.ListFindMode findMode,
                                     EntitySmartService.ReadPermissionCheckMode permissionCheckMode,
                                     EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        Kit<T, UUID> kit = entitySmartService.findByIdIn(entityIds, entityRepository(), entityGetIdFunction(), findMode);
        if (EntitySmartService.ReadPermissionCheckMode.none != permissionCheckMode)
            beforeReadChecks(kit, permissionCheckMode);
        Iterator<T> iterator = kit.iterator();
        while (iterator.hasNext()) {
            T entity = iterator.next();
            if (entity == null || permissionCheckMode.equals(EntitySmartService.ReadPermissionCheckMode.none))
                continue;
            if (isEntityReadDenied(entity, permissionCheckMode))
                iterator.remove();
            validateEntityAndThrow(entity, entityValidateMode);
        }
        return kit;
    }

    /**
     * Bulk hook between the batch fetch and the per-entity read-permission check loop: override to
     * preload everything {@link #isEntityReadDenied} needs (e.g. parent entities) with ONE bulk
     * query, so the per-entity check reads already-loaded data instead of querying per entity (N+1).
     * <p>
     * Not called for {@link EntitySmartService.ReadPermissionCheckMode#none}: no per-entity check follows in this
     * mode, and the unsafe path ({@code findEntitiesUnsafe} behind {@code loadUnsafe}, e.g. scheduler threads
     * without an ApiUser) passes exactly it. The guard lives here, in the caller — an override may do secure
     * loads as-is.
     */
    protected void beforeReadChecks(Kit<T, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
    }

    public String getValidationErrorMessage(T entity) throws ServiceException {
        if (entity instanceof EasyLoggable easyLoggable)
            return easyLoggable.logNormal() + " is invalid. Please check log for details";
        else
            return "entity of class[" + entity.getClass().getSimpleName() + "] is invalid";
    }

    public T findEntitySafeUncached(UUID entityId) throws ServiceException {
        return findEntity(entityId,
                EntitySmartService.FindMode.ifEmptyThrows,
                EntitySmartService.ReadPermissionCheckMode.ifDeniedThrows,
                EntitySmartService.EntityValidateMode.afterRead);
    }

    public T findEntityPublic(UUID entityId) throws ServiceException {
        return findEntity(entityId,
                EntitySmartService.FindMode.ifEmptyThrows,
                EntitySmartService.ReadPermissionCheckMode.none,
                EntitySmartService.EntityValidateMode.afterRead);
    }

    @SuppressWarnings("unchecked")
    public T findEntitySafe(UUID entityId) throws ServiceException {
        if (entityId == null)
            throw new ServiceException(ErrorCodeTwins.UUID_IS_NULL, "no " + entitySmartService.entityShortName(entityRepository()) + " can be found by null id");
        T entity = getCachedEntity(entityId);
        if (entity == null) {
            entity = findEntitySafeUncached(entityId);
            if (entity != null) {
                putCachedEntity(entityId, entity);
            }
        }
        return entity;
    }

    /**
     * Per-entity cache key — class-prefixed so different entity types never collide within the same scope.
     * Same shape the single-id read has always used; shared by the single- and multi-id cache paths.
     */
    protected String entityCacheKey(UUID entityId) {
        return getEntityClass().getSimpleName() + "_" + entityId;
    }

    /**
     * Looks up a single entity in the configured {@link CacheSupportType} cache, or null on miss / when
     * caching is disabled. Shared cache-read for both {@link #findEntitySafe(UUID)} and
     * {@link #findEntitiesSafe(Collection)}. REQUEST scope lives in {@link EntityRequestCacheHolder} —
     * a ThreadLocal request cache working identically in web requests, schedulers and {@code @Async}
     * (see its cleanup contract).
     */
    protected T getCachedEntity(UUID entityId) {
        switch (getCacheSupportType()) {
            case GLOBAL -> {
                Cache cache = cacheManager.getCache(getEntityClass().getSimpleName());
                if (cache != null) {
                    return cache.get(entityId, getEntityClass());
                }
            }
            case REQUEST -> {
                return EntityRequestCacheHolder.get(entityCacheKey(entityId));
            }
        }
        return null;
    }

    /**
     * Stores a single entity by id in the configured {@link CacheSupportType} cache. No-op for
     * {@link CacheSupportType#NONE}. REQUEST scope writes to {@link EntityRequestCacheHolder} — see its
     * cleanup contract. Shared cache-write for both read paths.
     */
    protected void putCachedEntity(UUID entityId, T entity) {
        switch (getCacheSupportType()) {
            case GLOBAL -> {
                Cache cache = cacheManager.getCache(getEntityClass().getSimpleName());
                if (cache != null) {
                    cache.put(entityId, entity);
                }
            }
            case REQUEST -> {
                EntityRequestCacheHolder.put(entityCacheKey(entityId), entity);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Class<T> getEntityClass() {
        Type genericSuperclass = getClass().getGenericSuperclass();
        if (genericSuperclass instanceof ParameterizedType) {
            Type[] actualTypeArguments = ((ParameterizedType) genericSuperclass).getActualTypeArguments();
            if (actualTypeArguments.length > 0) {
                return (Class<T>) actualTypeArguments[0];
            }
        }
        throw new IllegalStateException("Cannot determine entity class");
    }

    public enum CacheSupportType {
        GLOBAL, REQUEST, NONE
    }

    public CacheSupportType getCacheSupportType() {
        return CacheSupportType.NONE;
    }


    public T findEntitySafe(String entityKey) throws ServiceException {
        return findEntity(entityKey,
                EntitySmartService.FindMode.ifEmptyThrows,
                EntitySmartService.ReadPermissionCheckMode.ifDeniedThrows,
                EntitySmartService.EntityValidateMode.afterRead);
    }

    public T findEntityPublic(String entityKey) throws ServiceException {
        return findEntity(entityKey,
                EntitySmartService.FindMode.ifEmptyThrows,
                EntitySmartService.ReadPermissionCheckMode.none,
                EntitySmartService.EntityValidateMode.afterRead);
    }

    public Kit<T, UUID> findEntitiesSafe(Collection<UUID> entityIds) throws ServiceException {
        // Same per-id cache as findEntitySafe (GLOBAL or REQUEST, shared via getCachedEntity/putCachedEntity):
        // each requested id is looked up first, and only the misses trigger one bulk findEntities call.
        // Resolved entities are written back by id, so a second findEntitiesSafe with the same ids (e.g. a
        // calculated field's storage.load + calculate) is a pure in-memory read — no repeated SQL or
        // permission checks. NONE / absent web-request scope degrade to the uncached bulk call.
        if (getCacheSupportType() == CacheSupportType.NONE || entityIds == null || entityIds.isEmpty()) {
            return findEntities(entityIds,
                    EntitySmartService.ListFindMode.ifMissedThrows,
                    EntitySmartService.ReadPermissionCheckMode.ifDeniedThrows,
                    EntitySmartService.EntityValidateMode.afterRead);
        }
        Kit<T, UUID> result = new Kit<>(entityGetIdFunction(), DuplicateKeyMode.IGNORE);
        List<UUID> missedIds = new ArrayList<>();
        for (UUID id : entityIds) {
            T cached = getCachedEntity(id);
            if (cached != null) {
                result.add(cached);
            } else {
                missedIds.add(id);
            }
        }
        if (missedIds.isEmpty()) {
            return result;
        }
        Kit<T, UUID> loaded = findEntities(missedIds,
                EntitySmartService.ListFindMode.ifMissedThrows,
                EntitySmartService.ReadPermissionCheckMode.ifDeniedThrows,
                EntitySmartService.EntityValidateMode.afterRead);
        for (T entity : loaded.getCollection()) {
            putCachedEntity(entityGetIdFunction().apply(entity), entity);
            result.add(entity);
        }
        return result;
    }

    /**
     * Same as {@link #findEntitiesSafe}, but skips read-permission checks and entity validation entirely.
     * For system paths (schedulers, background jobs) that run without an ApiUser / request context and where
     * {@code isEntityReadDenied} / {@code validateEntity} may depend on it. Callers must guarantee data
     * isolation by other means (e.g. chunking by domain).
     */
    private Kit<T, UUID> findEntitiesUnsafe(Collection<UUID> entityIds) throws ServiceException {
        return findEntities(entityIds,
                EntitySmartService.ListFindMode.ifMissedThrows,
                EntitySmartService.ReadPermissionCheckMode.none,
                EntitySmartService.EntityValidateMode.none);
    }

    /**
     * Loads db entities for the {@link EntityCUD#getUpdateListSafe() update list} (which usually holds
     * client-provided deltas) into {@link EntityCUD#getDbEntityListSafe()}, skipping ids already
     * present there. Incremental by design: every consumer of the db state calls it first, so the db
     * is queried at most once per CUD instance (and served from the service cache, when on, beyond
     * that). The CUD must hold this service's entity type.
     */
    @SuppressWarnings("unchecked")
    public <E extends PublicCloneable<E>> void loadDBEntity(EntityCUD<E> cud) throws ServiceException {
        if (cud == null) {
            return;
        }
        List<E> updateList = cud.getUpdateListSafe();
        if (updateList.isEmpty()) {
            return;
        }
        Function<E, UUID> idFunction = (Function<E, UUID>) entityGetIdFunction();
        List<E> dbEntityList = cud.getDbEntityListSafe();
        Set<UUID> loadedIds = new HashSet<>();
        for (E dbEntity : dbEntityList) {
            loadedIds.add(idFunction.apply(dbEntity));
        }
        Set<UUID> missedIds = new LinkedHashSet<>();
        for (E update : updateList) {
            UUID id = idFunction.apply(update);
            if (id != null && !loadedIds.contains(id)) {
                missedIds.add(id);
            }
        }
        if (missedIds.isEmpty()) {
            return;
        }
        Kit<T, UUID> loaded = findEntitiesSafe(missedIds);
        for (T entity : loaded.getCollection()) {
            dbEntityList.add((E) entity);
        }
    }

    public T checkEntityReadAllow(T entity) throws ServiceException {
        isEntityReadDenied(entity, EntitySmartService.ReadPermissionCheckMode.ifDeniedThrows);
        return entity;
    }

    public boolean isEntityReadDenied(T entity) {
        try {
            return isEntityReadDenied(entity, EntitySmartService.ReadPermissionCheckMode.ifDeniedLog);
        } catch (ServiceException e) {
            log.warn("Incorrect method call", e);
            return true;
        }
    }

    protected boolean isDomainAccessDenied(UUID entityDomainId) throws ServiceException {
        if (entityDomainId == null) {
            return false;
        }
        var currentDomainId = authService.getApiUser().getDomainId();
        return !entityDomainId.equals(currentDomainId);
    }

    protected boolean checkDomainAccessDenied(UUID entityDomainId, String entityLog, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (isDomainAccessDenied(entityDomainId)) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entityLog + " is not allowed in current domain");
            return true;
        }
        return false;
    }

    @Override
    public abstract boolean isEntityReadDenied(T entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException;

    public boolean validateEntityAndLog(T entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entityValidateMode == EntitySmartService.EntityValidateMode.none)
            return true;
        if (!validateEntity(entity, entityValidateMode)) {
            log.error(getValidationErrorMessage(entity));
            return false;
        }
        return true;
    }

    @Override
    public void beforeValidateEntities(Collection<T> entities, EntitySmartService.EntityValidateMode entityValidateMode) {

    }

    public T saveSafe(T entity) throws ServiceException {
        validateEntityAndThrow(entity, EntitySmartService.EntityValidateMode.beforeSave);
        return entityRepository().save(entity);
    }

    public Iterable<T> saveSafe(Collection<T> entities) throws ServiceException {
        validateEntitiesAndThrow(entities, EntitySmartService.EntityValidateMode.beforeSave);
        return entitySmartService.saveAllAndLog(entities, entityRepository());
    }

    public T updateSafe(T entity, ChangesHelper changesHelper) throws ServiceException {
        if (changesHelper.hasChanges()) {
            validateEntityAndThrow(entity, EntitySmartService.EntityValidateMode.beforeSave);
            return entitySmartService.saveAndLogChanges(entity, entityRepository(), changesHelper);
        }
        return entity;
    }

    public Iterable<T> updateSafe(ChangesHelperMulti<T> changesHelperMulti) throws ServiceException {
        List<T> entityList = new ArrayList<>();
        StringBuilder changes = new StringBuilder();
        for (var entry : changesHelperMulti.entrySet()) {
            if (entry.getValue().hasChanges()) {
                validateEntityAndThrow(entry.getKey(), EntitySmartService.EntityValidateMode.beforeSave);
                entityList.add(entry.getKey());
                changes.append(entry.getValue().collectForLog());
            }
        }
        if (CollectionUtils.isNotEmpty(entityList))
            return entitySmartService.saveAllAndLogChanges(entityList, entityRepository(), changes);
        else
            return Collections.emptyList();
    }

    public void deleteSafe(UUID id) throws ServiceException {
        findEntitySafe(id);
        entitySmartService.deleteAndLog(id, entityRepository());
    }

    public void deleteSafe(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        Kit<T, UUID> entities = findEntitiesSafe(ids);

        if (entities.isNotEmpty()) {
            entitySmartService.deleteAllAndLog(entities.getIdSet(), entityRepository());
        }
    }

    public T validateEntityAndThrow(T entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entityValidateMode == EntitySmartService.EntityValidateMode.none)
            return entity;
        if (!validateEntity(entity, entityValidateMode)) {
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID, getValidationErrorMessage(entity));
        }
        return entity;
    }

    public Collection<T> validateEntitiesAndThrow(Collection<T> entities, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entityValidateMode == EntitySmartService.EntityValidateMode.none) {
            return entities;
        }

        if (!validateEntities(entities, entityValidateMode)) {
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID, "Entity from list is invalid");
        }

        return entities;
    }

    @Override
    public abstract boolean validateEntity(T entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException;

    // todo somehow force other devs to implement this method if they want to use validateEntitiesAndThrow
    public boolean validateEntities(Collection<T> entities, EntitySmartService.EntityValidateMode entityValidateMode) {
        return true;
    }

    public boolean logErrorAndReturnFalse(String message) {
        log.error(message);
        return false;
    }

    public boolean logErrorAndReturnTrue(String message) {
        log.error(message);
        return true;
    }

    protected <T, R> void updateEntityFieldByEntity(T updateEntity, T dbEntity, Function<T, R> getFunction, BiConsumer<T, R> setFunction, String field, ChangesHelper changesHelper) {
        //todo if the new field will have a nullify marker, then we will set the field to null,
        // which will throw an error when saving if the entity field should not be null
        R updateValue = getFunction.apply(updateEntity);
        R dbValue = getFunction.apply(dbEntity);
        if (!changesHelper.isChanged(field, dbValue, updateValue))
            return;
        if (updateValue instanceof UUID && UuidUtils.NULLIFY_MARKER.equals(updateValue))
            updateValue = null;
        setFunction.accept(dbEntity, updateValue);
    }

    protected <T, R> void updateEntityFieldByValue(Object updateValue, T dbEntity, Function<T, R> getFunction, BiConsumer<T, R> setFunction, String field, ChangesHelper changesHelper) {
        //todo if the new field will have a nullify marker, then we will set the field to null,
        // which will throw an error when saving if the entity field should not be null
        R dbValue = getFunction.apply(dbEntity);
        if (!changesHelper.isChanged(field, dbValue, updateValue))
            return;
        setFunction.accept(dbEntity, (R) updateValue);
    }

    protected <T, R> void updateEntityFieldByValueIfNotNull(Object updateValue, T dbEntity, Function<T, R> getFunction, BiConsumer<T, R> setFunction, String field, ChangesHelper changesHelper) {
        if (updateValue == null) {
            return;
        }

        R dbValue = getFunction.apply(dbEntity);
        if (!changesHelper.isChanged(field, dbValue, updateValue)) {
            return;
        }

        setFunction.accept(dbEntity, (R) updateValue);
    }

    /**
     * Updates a featurer field (id + params) of an entity. Null/0 featurer id keeps the current
     * featurer (params-only update); a null or empty params map is a no-op. checkValid runs only
     * when the featurer id changes. On params-only updates, declared-encrypted params absent from
     * newFeaturerParams are retained from the stored params (the read path strips them, so clients
     * cannot echo them back) — see FeaturerService.retainAbsentEncryptedParams.
     */
    protected <T> void updateEntityFeaturerField(
            T dbEntity,
            Integer newFeaturerId,
            HashMap<String, String> newFeaturerParams,
            Function<T, Integer> getFeaturerId,
            BiConsumer<T, Integer> setFeaturerId,
            Function<T, HashMap<String, String>> getParams,
            BiConsumer<T, HashMap<String, String>> setParams,
            String featurerIdField,
            String paramsField,
            Class<? extends Featurer> expectedClass,
            ChangesHelper changesHelper) throws ServiceException {

        Integer currentFeaturerId = getFeaturerId.apply(dbEntity);
        HashMap<String, String> currentParams = getParams.apply(dbEntity);

        if (newFeaturerId == null || newFeaturerId == 0) {
            if (MapUtils.isEmpty(newFeaturerParams))
                return;
            newFeaturerId = currentFeaturerId;
        }

        if (changesHelper.isChanged(featurerIdField, currentFeaturerId, newFeaturerId)) {
            featurerService.checkValid(newFeaturerId, newFeaturerParams, expectedClass);
            setFeaturerId.accept(dbEntity, newFeaturerId);
        } else {
            // same featurer: retain absent declared-encrypted keys instead of wiping stored secrets
            newFeaturerParams = featurerService.retainAbsentEncryptedParams(currentFeaturerId, currentParams, newFeaturerParams);
        }

        featurerService.prepareForStore(newFeaturerId, newFeaturerParams);

        if (changesHelper.isChanged(paramsField, currentParams, newFeaturerParams)) {
            setParams.accept(dbEntity, newFeaturerParams);
        }
    }

    /**
     * Strict variant of {@link #updateEntityFeaturerField}: the featurer params are validated on every update
     * (also when only the params change and the featurer stays the same), and a featurer switch without params
     * means "no params" instead of passing null down to the featurer.
     */
    protected <T> void updateEntityFeaturerFieldStrict(
            T dbEntity,
            Integer newFeaturerId,
            HashMap<String, String> newFeaturerParams,
            Function<T, Integer> getFeaturerId,
            BiConsumer<T, Integer> setFeaturerId,
            Function<T, HashMap<String, String>> getParams,
            BiConsumer<T, HashMap<String, String>> setParams,
            String featurerIdField,
            String paramsField,
            Class<? extends Featurer> expectedClass,
            ChangesHelper changesHelper) throws ServiceException {
        Integer currentFeaturerId = getFeaturerId.apply(dbEntity);
        boolean featurerGiven = newFeaturerId != null && newFeaturerId != 0;
        boolean featurerChanged = featurerGiven && !newFeaturerId.equals(currentFeaturerId);
        if (featurerChanged && newFeaturerParams == null)
            newFeaturerParams = new HashMap<>();
        if (!featurerChanged && MapUtils.isNotEmpty(newFeaturerParams)) {
            // params-only update: validate what will really be stored (absent encrypted params are retained)
            HashMap<String, String> effectiveParams = featurerService.retainAbsentEncryptedParams(currentFeaturerId, getParams.apply(dbEntity), newFeaturerParams);
            featurerService.checkValid(currentFeaturerId, effectiveParams, expectedClass);
        }
        updateEntityFeaturerField(dbEntity, newFeaturerId, newFeaturerParams, getFeaturerId, setFeaturerId, getParams, setParams,
                featurerIdField, paramsField, expectedClass, changesHelper);
    }

    /**
     * Deletes and flushes at once, so a foreign key that still points at one of the rows surfaces here as a
     * readable "in use" error instead of an anonymous constraint violation at commit time.
     */
    protected void deleteSafeOrInUse(Collection<UUID> ids, String inUseMessage) throws ServiceException {
        try {
            deleteSafe(ids);
            persistenceEntityManager.flush();
        } catch (RuntimeException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException
                        || cause instanceof org.springframework.dao.DataIntegrityViolationException)
                    throw new ServiceException(ErrorCodeTwins.ENTITY_IN_USE, inUseMessage);
            }
            throw e;
        }
    }

    protected void validateAndPrepareFeaturer(
            Integer featurerId,
            HashMap<String, String> featurerParams,
            Class<? extends Featurer> expectedClass) throws ServiceException {
        featurerService.checkValid(featurerId, featurerParams, expectedClass);
        featurerService.prepareForStore(featurerId, featurerParams);
    }

    public <E> void load(Collection<E> srcCollection,
                         Function<? super E, UUID> functionGetGroupingId,
                         Function<? super E, T> functionGetGroupingEntity,
                         BiConsumer<E, T> functionSetGroupingEntity) throws ServiceException {
        load(srcCollection, functionGetGroupingId, functionGetGroupingEntity, functionSetGroupingEntity, false);
    }

    /**
     * Bulk load without read-permission checks and entity validation (loads via {@link #findEntitiesUnsafe}).
     * For system paths (schedulers, background jobs) that run without an ApiUser / request context and where
     * {@code isEntityReadDenied} / {@code validateEntity} may depend on it. Callers must guarantee data
     * isolation by other means (e.g. chunking by domain).
     */
    public <E> void loadUnsafe(Collection<E> srcCollection,
                               Function<? super E, UUID> functionGetGroupingId,
                               Function<? super E, T> functionGetGroupingEntity,
                               BiConsumer<E, T> functionSetGroupingEntity) throws ServiceException {
        load(srcCollection, functionGetGroupingId, functionGetGroupingEntity, functionSetGroupingEntity, true);
    }

    private <E> void load(Collection<E> srcCollection,
                          Function<? super E, UUID> functionGetGroupingId,
                          Function<? super E, T> functionGetGroupingEntity,
                          BiConsumer<E, T> functionSetGroupingEntity,
                          boolean unsafe) throws ServiceException {
        if (CollectionUtils.isEmpty(srcCollection)) {
            return;
        }
        if (srcCollection.size() == 1 && functionGetGroupingEntity.apply(srcCollection.iterator().next()) != null) {
            return; //shortcut
        }
        List<E> needLoad = null;
        Set<UUID> groupingIds = null;
        Map<UUID, T> loadedMap = null;
        for (var item : srcCollection) {
            UUID id = functionGetGroupingId.apply(item);
            T entity = functionGetGroupingEntity.apply(item);

            if (entity != null) {
                if (loadedMap == null) {
                    loadedMap = new HashMap<>();
                }

                T previous = loadedMap.put(id, entity);
                if (previous != null && previous != entity) {
                    log.warn(
                            "Inconsistent grouping entity cache: multiple instances found for id={}, previousIdentity={}, currentIdentity={}",
                            id,
                            System.identityHashCode(previous),
                            System.identityHashCode(entity)
                    );
                }
            }
        }

        for (var item : srcCollection) {
            T entity = functionGetGroupingEntity.apply(item);
            UUID entityId = functionGetGroupingId.apply(item);
            if (entity == null && entityId != null) {
                if (loadedMap != null && loadedMap.containsKey(entityId)) {
                    functionSetGroupingEntity.accept(item, loadedMap.get(entityId));
                    continue;
                }
                if (needLoad == null) {
                    needLoad = new ArrayList<>();
                    groupingIds = new LinkedHashSet<>();
                }
                needLoad.add(item);
                groupingIds.add(entityId);
            }
        }
        if (needLoad == null) {
            return;
        }
        Kit<T, UUID> loaded = unsafe ? findEntitiesUnsafe(groupingIds) : findEntitiesSafe(groupingIds);
        for (var item : needLoad) {
            functionSetGroupingEntity.accept(item, loaded.get(functionGetGroupingId.apply(item)));
        }
    }

    // Not final: CGLIB proxies (transaction/logging aspects) cannot override final methods.
    // @SafeVarargs requires final/static/private, hence @SuppressWarnings here instead.
    @SuppressWarnings("unchecked")
    public <E> void load(Collection<E> srcCollection, LoadedField<E, T>... loadedFields) throws ServiceException {
        load(srcCollection, false, loadedFields);
    }

    /**
     * Multi-field counterpart of {@link #loadUnsafe(Collection, Function, Function, BiConsumer)}: every field of
     * every source is resolved with ONE {@link #findEntitiesUnsafe} read — no read-permission check, no
     * validation. Only where the secure {@link #load(Collection, LoadedField[])} cannot run or the read decision
     * is made elsewhere: threads without an ApiUser (schedulers, task-claim hooks), or a public cross-domain API
     * whose isolation is guarded by another flag (e.g. {@code resource.public}). Callers must guarantee data
     * isolation by other means.
     */
    // Not final: CGLIB proxies (transaction/logging aspects) cannot override final methods.
    // @SafeVarargs requires final/static/private, hence @SuppressWarnings here instead.
    @SuppressWarnings("unchecked")
    public <E> void loadUnsafe(Collection<E> srcCollection, LoadedField<E, T>... loadedFields) throws ServiceException {
        load(srcCollection, true, loadedFields);
    }

    @SafeVarargs
    private <E> void load(Collection<E> srcCollection, boolean unsafe, LoadedField<E, T>... loadedFields) throws ServiceException {
        if (CollectionUtils.isEmpty(srcCollection)) {
            return;
        }
        Set<UUID> groupingIds = null;
        for (E item : srcCollection) {
            for (LoadedField<E, T> field : loadedFields) {
                if (field.functionGetGroupingEntity().apply(item) == null) {
                    UUID id = field.functionGetGroupingId().apply(item);
                    if (id != null) {
                        if (groupingIds == null) {
                            groupingIds = new LinkedHashSet<>();
                        }
                        groupingIds.add(id);
                    }
                }
            }
        }
        if (groupingIds == null) {
            return;
        }

        Kit<T, UUID> loaded = unsafe ? findEntitiesUnsafe(groupingIds) : findEntitiesSafe(groupingIds);

        for (E item : srcCollection) {
            for (LoadedField<E, T> field : loadedFields) {
                if (field.functionGetGroupingEntity().apply(item) == null) {
                    UUID id = field.functionGetGroupingId().apply(item);
                    if (id != null) {
                        field.functionSetGroupingEntity()
                                .accept(item, loaded.get(id));
                    }
                }
            }
        }
    }

    public record LoadedField<E, T>(
            Function<? super E, UUID> functionGetGroupingId,
            Function<? super E, T> functionGetGroupingEntity,
            BiConsumer<E, T> functionSetGroupingEntity
    ) {
    }

    /**
     * Registers usages of this service's entities into the usages lists of the target entities:
     * finds all entities of this service where the field named by {@code usageType.entityFieldName}
     * (lombok Fields constant of the referencing entity) points to one of the targets and appends a
     * {@link Usage} to each referenced target. The referenced id is read via
     * {@code usageType.entityIdFunction} (getter reference, checked at the enum declaration site).
     * The usages list is lazily initialized; targets that end up with a null list keep it — callers
     * may normalize it afterwards (e.g. to {@code List.of()}).
     * Requires the entity repository to extend {@link JpaSpecificationExecutor}.
     */
    public <H extends UsageHolder> void registerUsages(Kit<H, UUID> targetKit, UsageType usageType) throws ServiceException {
        if (KitUtils.isEmpty(targetKit))
            return;
        if (!(entityRepository() instanceof JpaSpecificationExecutor))
            throw new ServiceException(ErrorCodeCommon.NOT_IMPLEMENTED,
                    "repository of " + entitySmartService.entityShortName(entityRepository()) + " must extend JpaSpecificationExecutor to register usages[" + usageType + "]");
        @SuppressWarnings("unchecked")
        JpaSpecificationExecutor<T> specificationExecutor = (JpaSpecificationExecutor<T>) entityRepository();
        Specification<T> specification = (root, query, cb) -> root.get(usageType.getEntityFieldName()).in(targetKit.getIdSet());
        for (T usageEntity : specificationExecutor.findAll(specification)) {
            UUID targetId = usageType.getEntityIdFunction().apply(usageEntity);
            if (targetId == null)
                continue;
            H target = targetKit.get(targetId);
            if (target == null)
                continue;
            addUsage(target, usageType, entityGetIdFunction().apply(usageEntity), usageEntity);
        }
    }

    protected static void addUsage(UsageHolder target, UsageType usageType, UUID usageEntityId, Object usageEntity) {
        List<Usage> usages = target.getUsages();
        if (usages == null) {
            usages = new ArrayList<>();
            target.setUsages(usages);
        }
        Usage usage = new Usage(usageType, usageEntityId);
        usage.setEntity(usageEntity);
        usages.add(usage);
    }

    public static <S, R, K, RI> void loadKit(
            Collection<S> srcCollection,
            Function<S, K> srcGetId,
            Function<S, Kit<R, RI>> srcGetKitField,
            BiConsumer<S, Kit<R, RI>> srcSetKitField,
            Function<Set<K>, Collection<R>> queryFunction,
            Function<R, RI> queryResultGetId,
            Function<R, K> queryResultGetGroupId,
            BiConsumer<R, S> setResultParent) {
        loadKit(srcCollection, srcGetId, srcGetKitField, srcSetKitField, queryFunction, queryResultGetId, queryResultGetGroupId, setResultParent, false);
    }

    public static <S, R, K, RI> void loadKit(
            Collection<S> srcCollection,
            Function<S, K> srcGetId,
            Function<S, Kit<R, RI>> srcGetKitField,
            BiConsumer<S, Kit<R, RI>> srcSetKitField,
            Function<Set<K>, Collection<R>> queryFunction,
            Function<R, RI> queryResultGetId,
            Function<R, K> queryResultGetGroupId,
            BiConsumer<R, S> setResultParent,
            boolean nullable) {
        Kit<S, K> needLoad = null;
        for (S src : srcCollection) {
            if (srcGetKitField.apply(src) == null) {
                if (needLoad == null)
                    needLoad = new Kit<>(srcGetId);
                if (nullable) {
                    var id = srcGetId.apply(src);
                    if (id != null)
                        needLoad.add(src);
                } else {
                    needLoad.add(src);
                }
            }
        }
        if (needLoad == null)
            return;
        // Group query results by groupId manually instead of using KitGrouped: KitGrouped indexes
        // the whole flat collection by queryResultGetId (e.g. locale) and throws on duplicate keys,
        // but that key is only unique per group, not globally. See I18nService.loadTranslations.
        Map<K, List<R>> grouped = new HashMap<>();
        for (R r : queryFunction.apply(needLoad.getIdSet())) {
            K groupId = queryResultGetGroupId.apply(r);
            if (groupId != null) {
                grouped.computeIfAbsent(groupId, k -> new ArrayList<>()).add(r);
            }
        }
        for (S src : needLoad) {
            List<R> items = grouped.get(srcGetId.apply(src));
            Kit<R, RI> kit = items != null && !items.isEmpty()
                    ? new Kit<>(items, queryResultGetId)
                    : Kit.emptyKit();
            // link every child back to the parent entity that owns this kit
            for (R r : kit) {
                setResultParent.accept(r, src);
            }
            srcSetKitField.accept(src, kit);
        }
    }

    public static <S, Q, TL, K, RI> void loadKit(
            Collection<S> srcCollection,
            Function<S, K> srcGetId,
            Function<S, Kit<TL, RI>> srcGetKitField,
            BiConsumer<S, Kit<TL, RI>> srcSetKitField,
            Function<Set<K>, Collection<Q>> queryFunction,
            Function<Q, TL> transformFunction,
            Function<TL, RI> resultGetId,
            Function<Q, RI> queryResultGetId,
            Function<Q, K> queryResultGetGroupId) {
        Kit<S, K> needLoad = null;
        for (S src : srcCollection) {
            if (srcGetKitField.apply(src) == null) {
                if (needLoad == null)
                    needLoad = new Kit<>(srcGetId);
                needLoad.add(src);
            }
        }
        if (needLoad == null)
            return;
        // Group query results by groupId manually instead of using KitGrouped: KitGrouped indexes
        // the whole flat collection by queryResultGetId and throws on duplicate keys, but that key
        // is only unique per group, not globally. See the note on the overload above.
        Map<K, List<Q>> grouped = new HashMap<>();
        for (Q q : queryFunction.apply(needLoad.getIdSet())) {
            K groupId = queryResultGetGroupId.apply(q);
            if (groupId != null) {
                grouped.computeIfAbsent(groupId, k -> new ArrayList<>()).add(q);
            }
        }
        for (S src : needLoad) {
            List<Q> items = grouped.get(srcGetId.apply(src));
            srcSetKitField.accept(src,
                    items != null && !items.isEmpty()
                            ? new Kit<>(items.stream().map(transformFunction).toList(), resultGetId)
                            : Kit.emptyKit());
        }
    }

    public static <T> List<T> loadStart(Collection<T> items, Function<T, LoadState> loadStateGetter, BiConsumer<T, LoadState> loadStateSetter) throws ServiceException {
        if (CollectionUtils.isEmpty(items)) {
            return Collections.emptyList();
        }
        List<T> filtered = new ArrayList<>();
        for (var item : items) {
            var itemState = loadStateGetter.apply(item);
            switch (itemState) {
                case LOADING:
                    throw new ServiceException(ErrorCodeTwins.RECURSIVE_LOAD_DETECTED);
                case LOAD_ERROR:
                    throw new ServiceException(ErrorCodeTwins.RECURSIVE_LOAD_DETECTED, "previous load was unsuccess");
                case LOADED:
                    continue;
                case NOT_LOADED:
                    filtered.add(item);
                    loadStateSetter.accept(item, LoadState.LOADING);
            }
        }
        return filtered;
    }

    public static <T> void loadFinish(Collection<T> items, BiConsumer<T, LoadState> setter) {
        loadStateUpdate(items, setter, LoadState.LOADED);
    }

    public static <T> void loadError(Collection<T> items, BiConsumer<T, LoadState> setter) {
        loadStateUpdate(items, setter, LoadState.LOAD_ERROR);
    }

    private static <T> void loadStateUpdate(Collection<T> items, BiConsumer<T, LoadState> setter, LoadState state) {
        if (CollectionUtils.isEmpty(items)) {
            return;
        }
        items.forEach(item -> setter.accept(item, state));
    }
}
