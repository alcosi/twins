package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceNB001Service extends FaceVariantsService<FaceNB001Entity> {
    private final FaceNB001Repository faceNB001Repository;
    private final FaceNB001MenuItemRepository faceNB001MenuItemRepository;
    private final FaceNB001BreadcrumbsService faceNB001BreadcrumbsService;
    private final FaceService faceService;
    private final ResourceService resourceService;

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
                faceNB001MenuItemRepository::findByFaceNB001IdInAndParentFaceMenuItemIdIsNullOrderByOrderAscKeyAsc,
                FaceNB001MenuItemEntity::getId,
                FaceNB001MenuItemEntity::getFaceNB001Id,
                FaceNB001MenuItemEntity::setFaceNB001);
    }

    /**
     * Resolves the breadcrumbs variant applicable to the current twin into the transient field
     * (null when no variant applies). Without a twin context (menu-only request) there is nothing
     * to resolve: validator rules and trail twin pointers are twin-relative by definition.
     */
    public void loadBreadcrumbs(FaceNB001Entity src) throws ServiceException {
        loadBreadcrumbs(Collections.singletonList(src));
    }

    public void loadBreadcrumbs(Collection<FaceNB001Entity> srcList) throws ServiceException {
        if (faceService.getRequestFacePointers().getCurrentTwin() == null)
            return;
        for (FaceNB001Entity src : srcList) {
            if (src.getBreadcrumbs() == null)
                src.setBreadcrumbs(faceNB001BreadcrumbsService.findSingleVariantSafe(src.getId()));
        }
    }

    /**
     * Bulk-loads all breadcrumbs config variants of each navbar. Admin-side helper for the
     * future FaceNB001Breadcrumbs search API - the rendered navbar DTO carries only the variant
     * resolved for the current twin (see {@link #loadBreadcrumbs}), never this listing.
     */
    public void loadBreadcrumbsVariants(FaceNB001Entity src) {
        loadBreadcrumbsVariants(Collections.singletonList(src));
    }

    public void loadBreadcrumbsVariants(Collection<FaceNB001Entity> srcList) {
        ArrayList<UUID> faceNB001Ids = new ArrayList<>();
        for (FaceNB001Entity src : srcList) {
            if (src.getBreadcrumbsVariants() == null && src.getId() != null)
                faceNB001Ids.add(src.getId());
        }
        if (faceNB001Ids.isEmpty())
            return;
        Map<UUID, List<FaceNB001BreadcrumbsEntity>> variantsByFaceNB001Id = faceNB001BreadcrumbsService.findByFaceNB001Ids(faceNB001Ids).stream()
                .collect(Collectors.groupingBy(FaceNB001BreadcrumbsEntity::getFaceNB001Id));
        for (FaceNB001Entity src : srcList) {
            if (src.getBreadcrumbsVariants() == null)
                src.setBreadcrumbsVariants(new Kit<>(variantsByFaceNB001Id.getOrDefault(src.getId(), Collections.emptyList()),
                        FaceNB001BreadcrumbsEntity::getId));
        }
    }
}
