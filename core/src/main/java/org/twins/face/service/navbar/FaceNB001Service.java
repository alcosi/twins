package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.*;
import org.twins.face.domain.navbar.nb001.FaceNB001Config;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceNB001Service extends FaceVariantsService<FaceNB001Entity> {

    private final FaceNB001Repository faceNB001Repository;
    private final FaceNB001MenuItemRepository faceNB001MenuItemRepository;
    private final FaceNB001BreadcrumbsRepository faceNB001BreadcrumbsRepository;
    private final FaceService faceService;
    private final ResourceService resourceService;
    private final FaceNB001MenuItemService faceNB001MenuItemService;
    private final FaceNB001BreadcrumbsService faceNB001BreadcrumbsService;

    @Override
    public CrudRepository<FaceNB001Entity, UUID> entityRepository() {
        return faceNB001Repository;
    }

    @Override
    public Function<FaceNB001Entity, UUID> entityGetIdFunction() {
        return FaceNB001Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceNB001Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceNB001Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceNB001Entity> getVariants(UUID of) {
        return faceNB001Repository.findByFaceId(of);
    }

    /**
     * Resolves the NB001 navbar variant for the current request context — the model the navbar mapper converts:
     * the navbar row with its menu tree and — when the request carries a current twin — the breadcrumbs variant
     * valid for that twin, together with the active menu item. Without a current twin only the menu is served.
     */
    public FaceNB001Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceNB001Entity navbar = findSingleVariant(faceId, currentTwinId);
        loadMenuItems(navbar);
        FaceNB001Config config = new FaceNB001Config()
                .setConfig(navbar)
                .setMenuItems(faceNB001MenuItemService.getMenuItemConfigs(navbar));
        // breadcrumbs resolve only with a twin context: without a current twin no breadcrumbs block is served,
        // and rule-based variants are treated as unsuitable (fail-closed, see FaceTwinPointerValidatorRuleService.isValid)
        if (faceService.getRequestFacePointers().getCurrentTwin() != null) {
            loadBreadcrumbs(navbar);
            FaceNB001BreadcrumbsEntity breadcrumbs = faceNB001BreadcrumbsService.findSingleVariantOrNull(navbar.getBreadcrumbs().getCollection());
            if (breadcrumbs != null)
                config.setBreadcrumbs(faceNB001BreadcrumbsService.getBreadcrumbsConfig(breadcrumbs));
        }
        return config;
    }

    public void loadFaces(FaceNB001Entity src) throws ServiceException {
        loadFaces(Collections.singletonList(src));
    }

    public void loadFaces(Collection<FaceNB001Entity> srcList) throws ServiceException {
        faceService.load(srcList,
                FaceNB001Entity::getFaceId,
                FaceNB001Entity::getFace,
                FaceNB001Entity::setFace);
    }

    public void loadIconResources(FaceNB001Entity src) throws ServiceException {
        loadIconResources(Collections.singletonList(src));
    }

    public void loadIconResources(Collection<FaceNB001Entity> srcList) throws ServiceException {
        resourceService.load(srcList,
                new LoadedField<>(FaceNB001Entity::getAdminAreaIconResourceId, FaceNB001Entity::getAdminAreaIconResource, FaceNB001Entity::setAdminAreaIconResource),
                new LoadedField<>(FaceNB001Entity::getUserAreaIconResourceId, FaceNB001Entity::getUserAreaIconResource, FaceNB001Entity::setUserAreaIconResource));
    }

    public void loadMenuItems(FaceNB001Entity src) {
        loadMenuItems(Collections.singletonList(src));
    }

    public void loadMenuItems(Collection<FaceNB001Entity> srcList) {
        loadKit(srcList,
                FaceNB001Entity::getId,
                FaceNB001Entity::getMenuItems,
                FaceNB001Entity::setMenuItems,
                faceNB001MenuItemRepository::findByFaceNB001IdInAndParentFaceMenuItemIdIsNullAndActiveTrueOrderByOrderAsc,
                FaceNB001MenuItemEntity::getId,
                FaceNB001MenuItemEntity::getFaceNB001Id,
                FaceNB001MenuItemEntity::setFaceNB001);
    }

    public void loadBreadcrumbs(FaceNB001Entity src) {
        loadBreadcrumbs(Collections.singletonList(src));
    }

    public void loadBreadcrumbs(Collection<FaceNB001Entity> srcList) {
        loadKit(srcList,
                FaceNB001Entity::getId,
                FaceNB001Entity::getBreadcrumbs,
                FaceNB001Entity::setBreadcrumbs,
                faceNB001BreadcrumbsRepository::findByFaceNB001IdInAndActiveTrue,
                FaceNB001BreadcrumbsEntity::getId,
                FaceNB001BreadcrumbsEntity::getFaceNB001Id,
                FaceNB001BreadcrumbsEntity::setFaceNB001);
    }
}
