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
    private final FaceNB001Repository faceNB001Repository;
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
        return faceNB001BreadcrumbsRepository.findByFaceNB001Id(faceNB001Id);
    }

    /**
     * Resolves the breadcrumbs variant for the given twin, or null when no variant applies
     * (the navbar is still served, just without breadcrumbs). An ambiguous config
     * (more than one suitable variant) still throws FACE_CONFIG_IS_NOT_UNIQ.
     */
    public FaceNB001BreadcrumbsEntity findSingleVariantSafe(UUID faceNB001Id, UUID currentTwinId) throws ServiceException {
        faceService.getRequestFacePointers().setCurrentTwinId(currentTwinId);
        return findSingleVariantSafe(faceNB001Id);
    }

    /**
     * Same resolution against the twin already set in the request context (see
     * {@link org.twins.core.service.face.RequestTwinPointers}); must not be called after the
     * pointer is already initialized with another twin. Without a twin context only null-rule
     * variants are considered — validator rules are twin-relative by definition.
     */
    public FaceNB001BreadcrumbsEntity findSingleVariantSafe(UUID faceNB001Id) throws ServiceException {
        List<FaceNB001BreadcrumbsEntity> variants = getVariants(faceNB001Id);
        List<FaceNB001BreadcrumbsEntity> suitable = faceService.getRequestFacePointers().getCurrentTwin() == null
                ? variants.stream().filter(v -> v.getTwinPointerValidatorRuleId() == null).toList()
                : filterVariants(variants);
        if (suitable.isEmpty())
            return null;
        if (suitable.size() > 1)
            throw new ServiceException(ErrorCodeTwins.FACE_CONFIG_IS_NOT_UNIQ, "too many suitable breadcrumbs config variants were found for faceNB001[" + faceNB001Id + "]");
        return suitable.getFirst();
    }

    /** Admin-side bulk lookup for the future FaceNB001Breadcrumbs search API. */
    public List<FaceNB001BreadcrumbsEntity> findByFaceNB001Ids(Collection<UUID> faceNB001Ids) {
        return faceNB001BreadcrumbsRepository.findByFaceNB001IdIn(faceNB001Ids);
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

    public void loadBreadcrumbsItems(FaceNB001BreadcrumbsEntity src) {
        loadBreadcrumbsItems(Collections.singletonList(src));
    }

    public void loadBreadcrumbsItems(Collection<FaceNB001BreadcrumbsEntity> srcList) {
        loadKit(srcList,
                FaceNB001BreadcrumbsEntity::getId,
                FaceNB001BreadcrumbsEntity::getItems,
                FaceNB001BreadcrumbsEntity::setItems,
                faceNB001BreadcrumbsItemRepository::findAllByFaceNB001BreadcrumbsIdInOrderByOrderAsc,
                FaceNB001BreadcrumbsItemEntity::getId,
                FaceNB001BreadcrumbsItemEntity::getFaceNB001BreadcrumbsId,
                FaceNB001BreadcrumbsItemEntity::setFaceNB001Breadcrumbs);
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
