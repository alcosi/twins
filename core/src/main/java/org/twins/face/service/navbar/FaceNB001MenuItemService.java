package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.service.twin.TwinService;
import org.twins.face.dao.navbar.nb001.FaceNB001Entity;
import org.twins.face.dao.navbar.nb001.FaceNB001MenuItemEntity;
import org.twins.face.dao.navbar.nb001.FaceNB001MenuItemRepository;
import org.twins.face.dao.navbar.nb001.FaceNB001Repository;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceNB001MenuItemService extends FaceMultiVariantsService<FaceNB001MenuItemEntity> {
    private final FaceNB001MenuItemRepository repository;
    private final FaceNB001Repository faceNB001Repository;
    private final FaceService faceService;
    private final I18nService i18nService;
    private final PermissionService permissionService;
    private final ResourceService resourceService;
    private final TwinSearchConfigService twinSearchConfigService;
    @Lazy
    private final TwinService twinService;

    @Override
    public CrudRepository<FaceNB001MenuItemEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<FaceNB001MenuItemEntity, UUID> entityGetIdFunction() {
        return FaceNB001MenuItemEntity::getId;
    }

    /**
     * All menu items of the given navbar variant row (face_nb001.id), ordered - the variant
     * semantics of {@link org.twins.core.service.face.FaceVariantsService} for this nested config.
     */
    @Override
    public List<FaceNB001MenuItemEntity> getVariants(UUID of) {
        return repository.findByFaceNB001IdOrderByOrderAsc(of);
    }

    @Override
    public boolean isEntityReadDenied(FaceNB001MenuItemEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceNB001MenuItemEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getFaceNB001Id() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty faceNB001Id");
        if (entity.getLabelI18nId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty labelI18nId");

        switch (entityValidateMode) {
            case beforeSave:
                // the item belongs to a concrete navbar variant row; the face check goes through it
                FaceNB001Entity ownerVariant = faceNB001Repository.findById(entity.getFaceNB001Id()).orElse(null);
                if (ownerVariant == null)
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " owner faceNB001[" + entity.getFaceNB001Id() + "] not found");
                faceService.findEntitySafe(ownerVariant.getFaceId());
                i18nService.findEntitySafe(entity.getLabelI18nId());
                if (entity.getDescriptionI18nId() != null)
                    i18nService.findEntitySafe(entity.getDescriptionI18nId());
                if (entity.getPermissionId() != null && (entity.getPermission() == null || !entity.getPermission().getId().equals(entity.getPermissionId())))
                    entity.setPermission(permissionService.findEntitySafe(entity.getPermissionId()));
                if (entity.getCounterTwinSearchId() != null && !SystemIds.TwinSearch.UNLIMITED.equals(entity.getCounterTwinSearchId()))
                    twinSearchConfigService.findEntitySafe(entity.getCounterTwinSearchId());
        }
        return true;
    }

    /** Menu items are ordered by {@code order}; nulls sort last. */
    @Override
    public List<FaceNB001MenuItemEntity> sort(Collection<FaceNB001MenuItemEntity> items) {
        List<FaceNB001MenuItemEntity> list = new ArrayList<>(items);
        list.sort(Comparator.comparing(FaceNB001MenuItemEntity::getOrder, Comparator.nullsLast(Integer::compareTo)));
        return list;
    }

    public void loadChildren(FaceNB001MenuItemEntity src) {
        loadChildren(Collections.singletonList(src));
    }

    public void loadChildren(Collection<FaceNB001MenuItemEntity> srcList) {
        loadKit(srcList,
                FaceNB001MenuItemEntity::getId,
                FaceNB001MenuItemEntity::getChildren,
                FaceNB001MenuItemEntity::setChildren,
                repository::findByParentFaceMenuItemIdInOrderByOrderAsc,
                FaceNB001MenuItemEntity::getId,
                FaceNB001MenuItemEntity::getParentFaceMenuItemId,
                FaceNB001MenuItemEntity::setParentFaceMenuItem);
    }

    public void loadIconResources(FaceNB001MenuItemEntity src) throws ServiceException {
        loadIconResources(Collections.singletonList(src));
    }

    public void loadIconResources(Collection<FaceNB001MenuItemEntity> srcList) throws ServiceException {
        resourceService.load(srcList,
                FaceNB001MenuItemEntity::getIconResourceId,
                FaceNB001MenuItemEntity::getIconResource,
                FaceNB001MenuItemEntity::setIconResource);
    }

    public void loadPermissions(FaceNB001MenuItemEntity src) throws ServiceException {
        loadPermissions(Collections.singletonList(src));
    }

    public void loadPermissions(Collection<FaceNB001MenuItemEntity> srcList) throws ServiceException {
        permissionService.load(srcList,
                FaceNB001MenuItemEntity::getPermissionId,
                FaceNB001MenuItemEntity::getPermission,
                FaceNB001MenuItemEntity::setPermission);
    }

    public void loadTargetTwins(FaceNB001MenuItemEntity src) throws ServiceException {
        loadTargetTwins(Collections.singletonList(src));
    }

    public void loadTargetTwins(Collection<FaceNB001MenuItemEntity> srcList) throws ServiceException {
        twinService.load(srcList,
                FaceNB001MenuItemEntity::getTargetTwinId,
                FaceNB001MenuItemEntity::getTargetTwin,
                FaceNB001MenuItemEntity::setTargetTwin);
    }

    public void loadCounters(FaceNB001MenuItemEntity src) {
        loadCounters(Collections.singletonList(src));
    }

    /**
     * Fills the transient counter badge for every item with counterTwinSearchId set. Each distinct
     * search is counted once through the configured pipeline (the header is resolved inside);
     * items without a configured search keep counter null. A failing search degrades to a null
     * counter (logged) instead of failing the whole navbar request. Items with counterAggregate
     * are resolved separately by {@link #aggregateCounter}, after children counters are filled.
     */
    public void loadCounters(Collection<FaceNB001MenuItemEntity> srcList) {
        Map<UUID, Long> counts = new HashMap<>();
        for (FaceNB001MenuItemEntity item : srcList) {
            if (item.getCounter() != null)
                continue;
            UUID searchId = item.getCounterTwinSearchId();
            if (searchId == null)
                continue;
            if (!counts.containsKey(searchId))
                counts.put(searchId, countSafely(searchId));
            item.setCounter(counts.get(searchId));
        }
    }

    private Long countSafely(UUID searchId) {
        try {
            return twinSearchConfigService.countConfigured(searchId, null, null);
        } catch (Exception e) {
            log.warn("Counter badge failed for twin search {}: {}", searchId, e.getMessage());
            return null;
        }
    }

    /**
     * Computes the counter badge as the sum of direct children counters, for items with
     * counterAggregate enabled and no own counterTwinSearchId (an own search always wins).
     * Must be called after children counters are already filled (i.e. after the childs
     * collection was processed by the mapper), so no extra DB queries are needed here.
     * The badge stays null when no child produced a counter.
     */
    public void aggregateCounter(FaceNB001MenuItemEntity src) {
        if (src.getCounter() != null
                || src.getCounterTwinSearchId() != null
                || !Boolean.TRUE.equals(src.getCounterAggregate())
                || src.getChildren() == null)
            return;
        long sum = 0;
        boolean any = false;
        for (FaceNB001MenuItemEntity child : src.getChildren()) {
            if (child.getCounter() != null) {
                sum += child.getCounter();
                any = true;
            }
        }
        if (any)
            src.setCounter(sum);
    }

}
