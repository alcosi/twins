package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twinpointer.TwinPointerService;
import org.twins.face.dao.navbar.nb001.*;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsService extends FaceVariantsService<FaceNB001BreadcrumbsEntity> {

    private final FaceNB001BreadcrumbsRepository faceNB001BreadcrumbsRepository;
    private final FaceNB001BreadcrumbsItemRepository faceNB001BreadcrumbsItemRepository;
    private final FaceNB001MenuItemService faceNB001MenuItemService;
    private final FaceTwinPointerService faceTwinPointerService;
    private final FaceService faceService;
    private final ResourceService resourceService;
    private final TwinPointerService twinPointerService;

    @Override
    public CrudRepository<FaceNB001BreadcrumbsEntity, UUID> entityRepository() {
        return faceNB001BreadcrumbsRepository;
    }

    @Override
    public Function<FaceNB001BreadcrumbsEntity, UUID> entityGetIdFunction() {
        return FaceNB001BreadcrumbsEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceNB001BreadcrumbsEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public List<FaceNB001BreadcrumbsEntity> getVariants(UUID faceId) {
        return faceNB001BreadcrumbsRepository.findByFaceId(faceId);
    }

    /**
     * Resolves the breadcrumbs variant for the given twin, or null when no variant applies
     * (the navbar is still served, just without breadcrumbs). An ambiguous config
     * (more than one suitable variant) still throws FACE_CONFIG_IS_NOT_UNIQ.
     */
    public FaceNB001BreadcrumbsEntity findSingleVariantSafe(UUID faceId, UUID currentTwinId) throws ServiceException {
        faceService.getRequestFacePointers().setCurrentTwinId(currentTwinId);
        List<FaceNB001BreadcrumbsEntity> variants = filterVariants(getVariants(faceId));
        if (variants.isEmpty())
            return null;
        if (variants.size() > 1)
            throw new ServiceException(ErrorCodeTwins.FACE_CONFIG_IS_NOT_UNIQ, "too many suitable breadcrumbs config variants were found for face[" + faceId + "]");
        return variants.getFirst();
    }

    @Override
    public boolean validateEntity(FaceNB001BreadcrumbsEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getFaceId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty faceId");
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getActiveFaceNB001MenuItemId() != null) {
                    FaceNB001MenuItemEntity menuItem = faceNB001MenuItemService.findEntitySafe(entity.getActiveFaceNB001MenuItemId());
                    if (!entity.getFaceId().equals(menuItem.getFaceId()))
                        return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " activeFaceNB001MenuItemId[" + entity.getActiveFaceNB001MenuItemId() + "] belongs to another face");
                }
        }
        return true;
    }

    public void loadBreadcrumbsItems(FaceNB001BreadcrumbsEntity src) {
        loadBreadcrumbsItems(Collections.singletonList(src));
    }

    public void loadBreadcrumbsItems(Collection<FaceNB001BreadcrumbsEntity> srcList) {
        loadKit(srcList,
                FaceNB001BreadcrumbsEntity::getId,
                FaceNB001BreadcrumbsEntity::getItems,
                FaceNB001BreadcrumbsEntity::setItems,
                faceNB001BreadcrumbsItemRepository::findAllByFaceNB001BreadcrumbsIdIn,
                FaceNB001BreadcrumbsItemEntity::getId,
                FaceNB001BreadcrumbsItemEntity::getFaceNB001BreadcrumbsId,
                FaceNB001BreadcrumbsItemEntity::setFaceNB001Breadcrumbs);
    }

    public void loadFace(FaceNB001BreadcrumbsEntity src) throws ServiceException {
        loadFace(Collections.singletonList(src));
    }

    public void loadFace(Collection<FaceNB001BreadcrumbsEntity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FaceNB001BreadcrumbsEntity::getFaceId,
                FaceNB001BreadcrumbsEntity::getFace,
                FaceNB001BreadcrumbsEntity::setFace);
    }

    public void loadIconResources(FaceNB001BreadcrumbsItemEntity src) throws ServiceException {
        loadIconResources(Collections.singletonList(src));
    }

    public void loadIconResources(Collection<FaceNB001BreadcrumbsItemEntity> srcCollection) throws ServiceException {
        resourceService.load(srcCollection,
                FaceNB001BreadcrumbsItemEntity::getIconResourceId,
                FaceNB001BreadcrumbsItemEntity::getIconResource,
                FaceNB001BreadcrumbsItemEntity::setIconResource);
    }

    public List<Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity>> getItemToTwinPairs(FaceNB001BreadcrumbsEntity entity) throws ServiceException {
        loadBreadcrumbsItems(entity);

        List<Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity>> ret = new ArrayList<>();
        for (var i : entity.getItems()) {
            ret.add(Pair.of(i, faceTwinPointerService.getPointer(i.getTwinPointerId())));
        }

        return ret;
    }

    public void loadItemTwinPointers(FaceNB001BreadcrumbsItemEntity src) throws ServiceException {
        loadItemTwinPointers(Collections.singletonList(src));
    }

    public void loadItemTwinPointers(Collection<FaceNB001BreadcrumbsItemEntity> srcCollection) throws ServiceException {
        twinPointerService.load(srcCollection,
                FaceNB001BreadcrumbsItemEntity::getTwinPointerId,
                FaceNB001BreadcrumbsItemEntity::getTwinPointer,
                FaceNB001BreadcrumbsItemEntity::setTwinPointer);
    }
}
