package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.face.FaceCounterBadgeService;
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
import org.twins.face.domain.navbar.nb001.FaceNB001MenuItemConfig;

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
    private final FaceCounterBadgeService faceCounterBadgeService;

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
        return repository.findByFaceNB001IdAndActiveTrueOrderByOrderAsc(of);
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

    /**
     * Resolves the menu item tree of the navbar for the current request context — the model the menu item mapper
     * converts: the root items valid for the twin, sorted by order, each with its children and its counter badge.
     * Part of the assembly of the navbar config ({@code FaceNB001Service.getConfig}). The menu items kit of the
     * navbar row is loaded by the caller.
     */
    public List<FaceNB001MenuItemConfig> getMenuItemConfigs(FaceNB001Entity navbar) throws ServiceException {
        return menuItemConfigs(navbar.getMenuItems());
    }

    /**
     * Resolves one level of menu items together with everything below it. Per level: the rows valid for the twin,
     * sorted by order; the children kits — one query for the whole level; the counter of every row counted from
     * its own saved search; the level below resolved the same way; and only then the aggregate counters, as the
     * sum of the direct children counters. A row hidden by its variant rule leaves the tree together with its
     * subtree and contributes nothing to the counter of its parent. The tree is loop-free (parent cycles are
     * rejected by the face_nb001_menu_item_compute_tree trigger), so the recursion needs no depth guard.
     */
    private List<FaceNB001MenuItemConfig> menuItemConfigs(Kit<FaceNB001MenuItemEntity, UUID> items) throws ServiceException {
        List<FaceNB001MenuItemEntity> validItems = filterVariantsSorted(items);
        loadChildren(validItems);
        faceCounterBadgeService.loadCounters(validItems);
        List<FaceNB001MenuItemConfig> menuItemConfigs = new ArrayList<>(validItems.size());
        for (FaceNB001MenuItemEntity item : validItems) {
            List<FaceNB001MenuItemConfig> children = menuItemConfigs(item.getChildren()); // the whole subtree, its counters filled
            faceCounterBadgeService.aggregateCounter(item);                               // after children counters are filled
            menuItemConfigs.add(new FaceNB001MenuItemConfig()
                    .setConfigEntity(item)
                    .setChildren(children)
                    .setCounter(item.getCounter()));
        }
        return menuItemConfigs;
    }

    public void loadChildren(FaceNB001MenuItemEntity src) {
        loadChildren(Collections.singletonList(src));
    }

    public void loadChildren(Collection<FaceNB001MenuItemEntity> srcList) {
        loadKit(srcList,
                FaceNB001MenuItemEntity::getId,
                FaceNB001MenuItemEntity::getChildren,
                FaceNB001MenuItemEntity::setChildren,
                repository::findByParentFaceMenuItemIdInAndActiveTrueOrderByOrderAsc,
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

}
