package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.action.TwinClassFieldPermissionEntity;
import org.twins.core.dao.action.TwinClassFieldPermissionRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twinclass.TwinClassService;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassFieldPermissionService extends EntitySecureFindServiceImpl<TwinClassFieldPermissionEntity> {
    private final TwinClassFieldPermissionRepository repository;
    @Lazy
    private final TwinClassService twinClassService;
    @Lazy
    private final TwinClassFieldService twinClassFieldService;
    @Lazy
    private final PermissionService permissionService;

    @Override
    public CrudRepository<TwinClassFieldPermissionEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<TwinClassFieldPermissionEntity, UUID> entityGetIdFunction() {
        return TwinClassFieldPermissionEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassFieldPermissionEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) {
        return false;
    }

    @Override
    public boolean validateEntity(TwinClassFieldPermissionEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) {
        return true;
    }

    public void loadTwinClass(TwinClassFieldPermissionEntity src) throws ServiceException {
        loadTwinClass(Collections.singletonList(src));
    }

    public void loadTwinClass(Collection<TwinClassFieldPermissionEntity> srcCollection) throws ServiceException {
        twinClassService.load(
                srcCollection,
                TwinClassFieldPermissionEntity::getTwinClassId,
                TwinClassFieldPermissionEntity::getTwinClass,
                TwinClassFieldPermissionEntity::setTwinClass
        );
    }

    public void loadTwinClassField(TwinClassFieldPermissionEntity src) throws ServiceException {
        loadTwinClassField(Collections.singletonList(src));
    }

    public void loadTwinClassField(Collection<TwinClassFieldPermissionEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(
                srcCollection,
                TwinClassFieldPermissionEntity::getTwinClassFieldId,
                TwinClassFieldPermissionEntity::getTwinClassField,
                TwinClassFieldPermissionEntity::setTwinClassField
        );
    }

    public void loadEditPermission(TwinClassFieldPermissionEntity src) throws ServiceException {
        loadEditPermission(Collections.singletonList(src));
    }

    public void loadEditPermission(Collection<TwinClassFieldPermissionEntity> srcCollection) throws ServiceException {
        permissionService.load(
                srcCollection,
                TwinClassFieldPermissionEntity::getEditPermissionId,
                TwinClassFieldPermissionEntity::getEditPermission,
                TwinClassFieldPermissionEntity::setEditPermission
        );
    }

    /**
     * Resolves the class-scoped edit permissions (TWINS-992, {@code twin_class_field_permission}) onto each
     * twin class: walks {@link TwinClassEntity#getExtendedClassIdSet()} nearest-first (the set is ordered
     * leaf-to-root, GLOBAL_ANCESTOR last), the nearest class with a row for the field wins — a row with
     * NULL editPermissionId is an explicit "no permission gate" and relaxes an ancestor restriction.
     * GLOBAL_ANCESTOR rows are the global default (unlike twin_action_permission, where the global ancestor
     * is deliberately skipped).
     * <p>
     * The result kit on the class is keyed by twinClassFieldId; empty kit = "loaded, nothing configured".
     * Null kit = not loaded yet (the idempotency guard).
     */
    public void loadClassFieldEditPermissions(Collection<TwinClassEntity> twinClasses) {
        List<TwinClassEntity> needLoad = new ArrayList<>();
        Set<UUID> allClassIds = new HashSet<>();
        for (TwinClassEntity twinClass : twinClasses) {
            if (twinClass.getFieldEditPermissionKit() != null)
                continue;
            needLoad.add(twinClass);
            allClassIds.addAll(twinClass.getExtendedClassIdSet()); // config is inherited
        }
        if (needLoad.isEmpty())
            return;
        List<TwinClassFieldPermissionEntity> rows = repository.findByTwinClassIdIn(allClassIds);
        Map<UUID, Map<UUID, TwinClassFieldPermissionEntity>> rowsByClass = new HashMap<>();
        for (TwinClassFieldPermissionEntity row : rows) {
            rowsByClass
                    .computeIfAbsent(row.getTwinClassId(), k -> new HashMap<>())
                    .put(row.getTwinClassFieldId(), row);
        }
        for (TwinClassEntity twinClass : needLoad) {
            Map<UUID, TwinClassFieldPermissionEntity> resolved = new HashMap<>();
            for (UUID classId : twinClass.getExtendedClassIdSet()) { // set order is important: nearest first
                Map<UUID, TwinClassFieldPermissionEntity> classRows = rowsByClass.get(classId);
                if (classRows == null)
                    continue;
                for (Map.Entry<UUID, TwinClassFieldPermissionEntity> entry : classRows.entrySet())
                    resolved.putIfAbsent(entry.getKey(), entry.getValue()); // nearest class wins
            }
            twinClass.setFieldEditPermissionKit(resolved);
        }
    }
}
