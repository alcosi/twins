package org.cambium.service;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;

public interface EntitySecureFindService<T> {
    UUID checkId(UUID id, EntitySmartService.CheckMode checkMode) throws ServiceException;
    T findEntity(UUID entityId,
                 EntitySmartService.FindMode findMode,
                 EntitySmartService.ReadPermissionCheckMode permissionCheckMode,
                 EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException;
    T findEntity(String key,
                 EntitySmartService.FindMode findMode,
                 EntitySmartService.ReadPermissionCheckMode permissionCheckMode,
                 EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException;
    Kit<T, UUID> findEntities(Collection<UUID> entityId,
                              EntitySmartService.ListFindMode findMode,
                              EntitySmartService.ReadPermissionCheckMode permissionCheckMode,
                              EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException;
    boolean isEntityReadDenied(T entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException;
    boolean validateEntity(T entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException;

    default boolean validateEntities(Collection<T> entities, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        beforeValidateEntities(entities, entityValidateMode);
        for (T entity : entities) {
            if (!validateEntity(entity, entityValidateMode)) return false;
        }
        return true;
    }

    default void beforeValidateEntity(T entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        beforeValidateEntities(Collections.singletonList(entity), entityValidateMode);
    }

    /**
     * Batch pre-validation hook, invoked ONCE for a whole batch right before the per-entity
     * read-permission check / validation loop. Intended for bulk preparation of the entities — e.g. loading
     * {@code @Transient} runtime legs that used to be fetched EAGER by a {@code @ManyToOne} — so that
     * {@link #isEntityReadDenied} / {@link #validateEntity} do not have to resolve them one entity at a
     * time (N+1). Called from {@link EntitySecureFindServiceImpl#findEntities} (read path, after the bulk find)
     * and from {@link #validateEntities}. Default implementation is a no-op. Implementations should do nothing
     * for modes they do not care about. No null / empty guards are needed when the override just delegates to
     * the base {@code load(...)}: it returns early for those, and the batch comes from the bulk find (no null
     * elements).
     */
    void beforeValidateEntities(Collection<T> entities, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException;
}
