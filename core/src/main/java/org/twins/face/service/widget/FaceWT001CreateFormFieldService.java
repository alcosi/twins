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
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormFieldService extends FaceMultiVariantsService<FaceWT001CreateFormFieldEntity> {
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT001CreateFormFieldEntity, UUID> entityRepository() {
        return faceWT001CreateFormFieldRepository;
    }

    @Override
    public Function<FaceWT001CreateFormFieldEntity, UUID> entityGetIdFunction() {
        return FaceWT001CreateFormFieldEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001CreateFormFieldEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001CreateFormFieldEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001CreateFormFieldEntity> getVariants(UUID faceWT001CreateFormId) {
        return faceWT001CreateFormFieldRepository.findByFaceWT001CreateFormId(faceWT001CreateFormId);
    }

    public void loadTwinClassFields(FaceWT001CreateFormFieldEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001CreateFormFieldEntity::getTwinClassFieldId,
                FaceWT001CreateFormFieldEntity::getTwinClassField,
                FaceWT001CreateFormFieldEntity::setTwinClassField);
    }
}
