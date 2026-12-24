package org.twins.face.service.navbar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.stringifier.Stringifier;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twinpointer.TwinPointerService;
import org.twins.face.dao.navbar.nb001.*;
import org.twins.face.domain.navbar.nb001.FaceNB001BreadcrumbsItemConfig;

import java.util.*;
import java.util.function.Function;

/**
 * Breadcrumbs trail item ({@code face_nb001_breadcrumbs_item}): an ordered rule-variant of the
 * breadcrumbs config (visibility per current twin via the variant rule, position via {@code order});
 * the twin the user navigates to on click is resolved at render time through the item's target
 * twin pointer. The items kit
 * of a breadcrumbs config is loaded by the parent's
 * {@link FaceNB001BreadcrumbsService#loadBreadcrumbsItems}.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsItemService extends FaceMultiVariantsService<FaceNB001BreadcrumbsItemEntity> {
    private final FaceNB001BreadcrumbsItemRepository repository;
    private final FaceNB001BreadcrumbsRepository faceNB001BreadcrumbsRepository;
    private final FaceNB001Repository faceNB001Repository;
    private final FaceService faceService;
    private final I18nService i18nService;
    private final ResourceService resourceService;
    private final TwinPointerService twinPointerService;
    private final FaceTwinPointerService faceTwinPointerService;
    private final FeaturerService featurerService;

    @Override
    public CrudRepository<FaceNB001BreadcrumbsItemEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<FaceNB001BreadcrumbsItemEntity, UUID> entityGetIdFunction() {
        return FaceNB001BreadcrumbsItemEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceNB001BreadcrumbsItemEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the permission verdict climbs the ownership chain: item -> breadcrumbs -> navbar variant -> face
        if (entity.getFaceNB001Breadcrumbs() == null)
            entity.setFaceNB001Breadcrumbs(faceNB001BreadcrumbsRepository.findById(entity.getFaceNB001BreadcrumbsId()).orElse(null));
        FaceNB001BreadcrumbsEntity ownerBreadcrumbs = entity.getFaceNB001Breadcrumbs();
        if (ownerBreadcrumbs != null && ownerBreadcrumbs.getFace() == null) {
            FaceNB001Entity ownerVariant = faceNB001Repository.findById(ownerBreadcrumbs.getFaceNB001Id()).orElse(null);
            if (ownerVariant != null)
                ownerBreadcrumbs.setFace(findFaceForReadCheck(ownerVariant.getFaceId()));
        }
        if (ownerBreadcrumbs == null || ownerBreadcrumbs.getFace() == null)
            return true; // the ownership chain is broken - nothing to inherit the permission from
        return faceService.isEntityReadDenied(ownerBreadcrumbs.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceNB001BreadcrumbsItemEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getFaceNB001BreadcrumbsId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty faceNB001BreadcrumbsId");
        if (entity.getOrder() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty order");
        if (entity.getTargetTwinPointerId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty targetTwinPointerId");
        switch (entityValidateMode) {
            case beforeSave:
                FaceNB001BreadcrumbsEntity ownerBreadcrumbs = faceNB001BreadcrumbsRepository.findById(entity.getFaceNB001BreadcrumbsId()).orElse(null);
                if (ownerBreadcrumbs == null)
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " owner faceNB001Breadcrumbs[" + entity.getFaceNB001BreadcrumbsId() + "] not found");
                FaceNB001Entity ownerVariant = faceNB001Repository.findById(ownerBreadcrumbs.getFaceNB001Id()).orElse(null);
                if (ownerVariant == null)
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " owner faceNB001[" + ownerBreadcrumbs.getFaceNB001Id() + "] not found");
                faceService.findEntitySafe(ownerVariant.getFaceId());
                if (entity.getTargetTwinPointer() == null || !entity.getTargetTwinPointer().getId().equals(entity.getTargetTwinPointerId()))
                    entity.setTargetTwinPointer(twinPointerService.findEntitySafe(entity.getTargetTwinPointerId()));
                if (entity.getLabelI18nId() != null)
                    i18nService.findEntitySafe(entity.getLabelI18nId());
        }
        return true;
    }

    @Override
    public List<FaceNB001BreadcrumbsItemEntity> getVariants(UUID of) {
        return repository.findByFaceNB001BreadcrumbsIdAndActiveTrueOrderByOrderAsc(of);
    }

    /**
     * Resolves the breadcrumb items for the current request context — the model the item mapper converts: every
     * row with its target twin resolved by the pointer and its label computed. Part of the assembly of the navbar
     * config ({@code FaceNB001Service.getConfig}); the caller passes the rows valid for the twin, sorted by
     * order.
     */
    public List<FaceNB001BreadcrumbsItemConfig> getItemConfigs(List<FaceNB001BreadcrumbsItemEntity> items) throws ServiceException {
        List<FaceNB001BreadcrumbsItemConfig> itemConfigs = new ArrayList<>(items.size());
        for (FaceNB001BreadcrumbsItemEntity item : items) {
            // Contract: an unresolved breadcrumb pointer yields a null target twin (and the i18n label),
            // it must not fail the whole NB001 response (see ai/handoff/TWINS-961-handoff-2.md).
            TwinEntity twin = resolveTargetTwinOrNull(item.getTargetTwinPointerId());
            // label priority: the stringifier featurer (twin-derived) wins over the static i18n
            // label; a null stringifier result (or no target twin resolved) falls back to i18n
            String stringifiedLabel = null;
            if (twin != null && item.getStringifierFeaturerId() != null) {
                Stringifier stringifier = featurerService.getFeaturer(item.getStringifierFeaturerId(), Stringifier.class);
                stringifiedLabel = stringifier.stringify(twin, item.getStringifierParams());
            }
            itemConfigs.add(new FaceNB001BreadcrumbsItemConfig()
                    .setConfigEntity(item)
                    .setTargetTwin(twin)
                    .setLabel(stringifiedLabel != null ? stringifiedLabel : I18nCacheHolder.addId(item.getLabelI18nId())));
        }
        return itemConfigs;
    }

    /**
     * The target twin of a breadcrumb item, resolved by the pointer for the current request twin. Fail-soft: an
     * unresolved pointer yields null with a warning, the response is not failed.
     */
    private TwinEntity resolveTargetTwinOrNull(UUID targetTwinPointerId) {
        if (faceService.getRequestFacePointers().getCurrentTwin() == null || targetTwinPointerId == null) {
            return null;
        }
        try {
            return faceTwinPointerService.getPointer(targetTwinPointerId);
        } catch (Exception e) {
            log.warn("Breadcrumb pointer[{}] unresolved for current twin: {}", targetTwinPointerId, e.getMessage());
            return null;
        }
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

}
