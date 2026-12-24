package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.face.dao.navbar.nb001.*;
import org.twins.face.domain.navbar.nb001.FaceNB001BreadcrumbsConfig;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsService extends FaceVariantsService<FaceNB001BreadcrumbsEntity> {

    private final FaceNB001BreadcrumbsRepository faceNB001BreadcrumbsRepository;
    private final FaceNB001BreadcrumbsItemRepository faceNB001BreadcrumbsItemRepository;
    private final FaceNB001Repository faceNB001Repository;
    private final FaceNB001MenuItemService faceNB001MenuItemService;
    private final FaceNB001BreadcrumbsItemService faceNB001BreadcrumbsItemService;
    private final FaceService faceService;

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
        if (entity.getFace() == null) {
            // breadcrumbs belong to a concrete face_nb001 variant row; the face (and thus the
            // permission verdict) is taken from that row, not referenced directly
            FaceNB001Entity ownerVariant = faceNB001Repository.findById(entity.getFaceNB001Id()).orElse(null);
            if (ownerVariant != null)
                entity.setFace(findFaceForReadCheck(ownerVariant.getFaceId()));
        }
        if (entity.getFace() == null)
            return true; // the owning navbar variant row is gone - nothing to inherit the permission from
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public List<FaceNB001BreadcrumbsEntity> getVariants(UUID faceNB001Id) {
        return faceNB001BreadcrumbsRepository.findByFaceNB001IdAndActiveTrue(faceNB001Id);
    }

    @Override
    public boolean validateEntity(FaceNB001BreadcrumbsEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getFaceNB001Id() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty faceNB001Id");
        switch (entityValidateMode) {
            case beforeSave:
                FaceNB001Entity ownerVariant = faceNB001Repository.findById(entity.getFaceNB001Id()).orElse(null);
                if (ownerVariant == null)
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " owner faceNB001[" + entity.getFaceNB001Id() + "] not found");
                if (entity.getActiveFaceNB001MenuItemId() != null) {
                    // menu items belong to the same variant row the breadcrumbs belong to
                    FaceNB001MenuItemEntity menuItem = faceNB001MenuItemService.findEntitySafe(entity.getActiveFaceNB001MenuItemId());
                    if (!ownerVariant.getId().equals(menuItem.getFaceNB001Id()))
                        return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " activeFaceNB001MenuItemId[" + entity.getActiveFaceNB001MenuItemId() + "] belongs to another faceNB001 variant");
                }
        }
        return true;
    }

    /**
     * Resolves the breadcrumbs variant of the navbar for the current request context — part of the assembly of
     * the navbar config ({@code FaceNB001Service.getConfig}): the breadcrumbs row with its item configs valid for
     * the twin. The caller passes a variant already selected for the twin
     * ({@code findSingleVariantOrNull}); the items kit is loaded here.
     */
    public FaceNB001BreadcrumbsConfig getBreadcrumbsConfig(FaceNB001BreadcrumbsEntity breadcrumbs) throws ServiceException {
        loadBreadcrumbsItems(breadcrumbs);
        List<FaceNB001BreadcrumbsItemEntity> validItems = faceNB001BreadcrumbsItemService.filterVariantsSorted(breadcrumbs.getItems());
        return new FaceNB001BreadcrumbsConfig()
                .setConfigEntity(breadcrumbs)
                .setItems(faceNB001BreadcrumbsItemService.getItemConfigs(validItems));
    }

    public void loadBreadcrumbsItems(FaceNB001BreadcrumbsEntity src) {
        loadBreadcrumbsItems(Collections.singletonList(src));
    }

    public void loadBreadcrumbsItems(Collection<FaceNB001BreadcrumbsEntity> srcList) {
        loadKit(srcList,
                FaceNB001BreadcrumbsEntity::getId,
                FaceNB001BreadcrumbsEntity::getItems,
                FaceNB001BreadcrumbsEntity::setItems,
                faceNB001BreadcrumbsItemRepository::findAllByFaceNB001BreadcrumbsIdInAndActiveTrueOrderByOrderAsc,
                FaceNB001BreadcrumbsItemEntity::getId,
                FaceNB001BreadcrumbsItemEntity::getFaceNB001BreadcrumbsId,
                FaceNB001BreadcrumbsItemEntity::setFaceNB001Breadcrumbs);
    }
}
