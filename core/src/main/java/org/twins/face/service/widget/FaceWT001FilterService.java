package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormRepository;
import org.twins.face.dao.widget.wt001.FaceWT001FilterRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001FilterService extends FaceMultiVariantsService<FaceWT001FilterFormFieldEntity> {
    private final FaceWT001FilterRepository faceWT001FilterRepository;
    private final FaceWT001FilterFormRepository faceWT001FilterFormRepository;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT001FilterFormFieldEntity, UUID> entityRepository() {
        return faceWT001FilterRepository;
    }

    @Override
    public Function<FaceWT001FilterFormFieldEntity, UUID> entityGetIdFunction() {
        return FaceWT001FilterFormFieldEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001FilterFormFieldEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001FilterFormFieldEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entityValidateMode != EntitySmartService.EntityValidateMode.beforeSave)
            return true;
        FaceWT001FilterFormEntity ownerForm = entity.getFaceWT001FilterFormId() == null ? null
                : faceWT001FilterFormRepository.findById(entity.getFaceWT001FilterFormId()).orElse(null);
        if (ownerForm == null)
            return logErrorAndReturnFalse(entity.logNormal() + " filter form " + entity.getFaceWT001FilterFormId() + " does not exist");
        if (entity.getChainFaceWT001FilterFormId() == null)
            return true;
        // a field that opens a chain form must be a link: the chain form narrows the
        // dropdown of the twins that link offers
        loadTwinClassFields(entity);
        if (twinClassFieldService.getConfiguredLink(entity.getTwinClassField()) == null)
            return logErrorAndReturnFalse(entity.logNormal() + " has a chain filter form, so its twinClassField[" + entity.getTwinClassFieldId() + "] must point to a twin via a link");
        FaceWT001FilterFormEntity chainForm = faceWT001FilterFormRepository.findById(entity.getChainFaceWT001FilterFormId()).orElse(null);
        if (chainForm == null)
            return logErrorAndReturnFalse(entity.logNormal() + " chain filter form " + entity.getChainFaceWT001FilterFormId() + " does not exist");
        if (chainForm.getFaceWT001Id() == null || !chainForm.getFaceWT001Id().equals(ownerForm.getFaceWT001Id()))
            return logErrorAndReturnFalse(entity.logNormal() + " chain filter form " + entity.getChainFaceWT001FilterFormId() + " belongs to another widget");
        return true;
    }

    @Override
    public List<FaceWT001FilterFormFieldEntity> getVariants(UUID faceWT001FilterFormId) {
        return faceWT001FilterRepository.findByFaceWT001FilterFormIdAndActiveTrue(faceWT001FilterFormId);
    }

    public void loadTwinClassFields(FaceWT001FilterFormFieldEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001FilterFormFieldEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001FilterFormFieldEntity::getTwinClassFieldId,
                FaceWT001FilterFormFieldEntity::getTwinClassField,
                FaceWT001FilterFormFieldEntity::setTwinClassField);
    }
}
