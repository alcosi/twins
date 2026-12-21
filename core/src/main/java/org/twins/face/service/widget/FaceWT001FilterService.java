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
import org.twins.face.dao.widget.wt001.FaceWT001FilterEntity;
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
public class FaceWT001FilterService extends FaceMultiVariantsService<FaceWT001FilterEntity> {
    private final FaceWT001FilterRepository faceWT001FilterRepository;
    private final FaceWT001FilterFormRepository faceWT001FilterFormRepository;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT001FilterEntity, UUID> entityRepository() {
        return faceWT001FilterRepository;
    }

    @Override
    public Function<FaceWT001FilterEntity, UUID> entityGetIdFunction() {
        return FaceWT001FilterEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001FilterEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001FilterEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entityValidateMode != EntitySmartService.EntityValidateMode.beforeSave)
            return true;
        if (entity.getFaceWT001FilterFormId() == null
                || faceWT001FilterFormRepository.findById(entity.getFaceWT001FilterFormId()).isEmpty())
            return logErrorAndReturnFalse(entity.logNormal() + " filter form " + entity.getFaceWT001FilterFormId() + " does not exist");
        // a field that already opens a chain form must stay a link: the chain form narrows the
        // dropdown of the twins that link offers
        if (faceWT001FilterFormRepository.existsByChainFaceWT001FilterFormFieldId(entity.getId())) {
            loadTwinClassFields(entity);
            if (twinClassFieldService.getConfiguredLink(entity.getTwinClassField()) == null)
                return logErrorAndReturnFalse(entity.logNormal() + " has a chain filter form, so its twinClassField[" + entity.getTwinClassFieldId() + "] must point to a twin via a link");
        }
        return true;
    }

    @Override
    public List<FaceWT001FilterEntity> getVariants(UUID faceWT001FilterFormId) {
        return faceWT001FilterRepository.findByFaceWT001FilterFormIdAndActiveTrue(faceWT001FilterFormId);
    }

    public void loadTwinClassFields(FaceWT001FilterEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001FilterEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001FilterEntity::getTwinClassFieldId,
                FaceWT001FilterEntity::getTwinClassField,
                FaceWT001FilterEntity::setTwinClassField);
    }
}
