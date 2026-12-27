package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.KitGrouped;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.attachment.TwinAttachmentRestrictionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.service.attachment.AttachmentRestrictionService;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt004.FaceWT004Entity;
import org.twins.face.dao.widget.wt004.FaceWT004Repository;
import org.twins.face.domain.widget.wt004.FaceWT004Config;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT004Service extends FacePointedService<FaceWT004Entity, FaceWT004Config> {
    private final FaceWT004Repository faceWT004Repository;
    private final FaceService faceService;
    private final AttachmentRestrictionService attachmentRestrictionService;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT004Entity, UUID> entityRepository() {
        return faceWT004Repository;
    }

    @Override
    public Function<FaceWT004Entity, UUID> entityGetIdFunction() {
        return FaceWT004Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT004Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT004Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT004Entity> getVariants(UUID of) {
        return faceWT004Repository.findByFaceId(of);
    }

    public void loadImagesTwinClassFields(FaceWT004Entity src) throws ServiceException {
        loadImagesTwinClassFields(Collections.singletonList(src));
    }

    public void loadImagesTwinClassFields(Collection<FaceWT004Entity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT004Entity::getImagesTwinClassFieldId,
                FaceWT004Entity::getImagesTwinClassField,
                FaceWT004Entity::setImagesTwinClassField);
    }

    public void loadRestriction(FaceWT004Config faceConfigRootPointed) throws ServiceException {
        loadRestriction(Collections.singletonList(faceConfigRootPointed));
    }

    public void loadRestriction(Collection<FaceWT004Config> faceConfigRootPointeds) throws ServiceException {
        if (faceConfigRootPointeds.isEmpty()) {
            return;
        }

        Map<Boolean, List<FaceWT004Config>> groupedFaces = faceConfigRootPointeds.stream()
                .filter(pf -> pf.getConfigEntity().getTwinAttachmentRestriction() == null)
                .collect(Collectors.partitioningBy(
                        pf -> pf.getConfigEntity().getImagesTwinClassFieldId() != null
                ));

        List<FaceWT004Config> facesWithImageFieldId = groupedFaces.get(true);
        List<FaceWT004Config> facesWithoutImageFieldId = groupedFaces.get(false);

        loadRestrictionsFromFieldTyper(facesWithImageFieldId);
        loadGeneralAttachmentRestrictions(facesWithoutImageFieldId);
    }

    private void loadRestrictionsFromFieldTyper(List<FaceWT004Config> faceConfigRootPointedList) throws ServiceException {
        if (faceConfigRootPointedList.isEmpty()) {
            return;
        }

        KitGrouped<FaceWT004Entity, UUID, UUID> faceWT004GroupedByImageFieldId = new KitGrouped<>(
                faceConfigRootPointedList.stream().map(FaceWT004Config::getConfigEntity).toList(), FaceWT004Entity::getId, FaceWT004Entity::getImagesTwinClassFieldId);

        Map<UUID, TwinAttachmentRestrictionEntity> restrictionMap = attachmentRestrictionService.getRestrictionsFromFieldTyper(faceWT004GroupedByImageFieldId.getGroupedKeySet());

        for (var wt004 : faceWT004GroupedByImageFieldId) {
            wt004.setTwinAttachmentRestriction(restrictionMap.get(wt004.getImagesTwinClassFieldId()));
        }
    }

    private void loadGeneralAttachmentRestrictions(List<FaceWT004Config> faceConfigRootPointedList) throws ServiceException {
        if (faceConfigRootPointedList.isEmpty()) {
            return;
        }

        attachmentRestrictionService.loadGeneralRestrictions(
                faceConfigRootPointedList.stream().map(FaceWT004Config::getTargetTwin).map(TwinEntity::getTwinClass).toList());

        for (var pointedFace : faceConfigRootPointedList) {
            pointedFace.getConfigEntity().setTwinAttachmentRestriction(pointedFace.getTargetTwin().getTwinClass().getGeneralAttachmentRestriction());
        }
    }
    /**
     * Resolves the WT004 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row. The widget carries no request data of its own, so the config is the pointed part
     * alone. The widget mapper receives it ready and evaluates nothing.
     */
    public FaceWT004Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        return findPointedFace(faceId, currentTwinId);
    }

    @Override
    public FaceWT004Config createConfig() {
        return new FaceWT004Config();
    }
}
