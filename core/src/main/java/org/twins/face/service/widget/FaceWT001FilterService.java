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
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterEntity;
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
        return true;
    }

    @Override
    public List<FaceWT001FilterEntity> getVariants(UUID faceWT001Id) {
        return faceWT001FilterRepository.findByFaceWT001Id(faceWT001Id);
    }

    public void loadFilters(FaceWT001Entity src) {
        loadFilters(Collections.singletonList(src));
    }

    public void loadFilters(Collection<FaceWT001Entity> srcList) {
        loadKit(srcList,
                FaceWT001Entity::getId,
                FaceWT001Entity::getFilters,
                FaceWT001Entity::setFilters,
                faceWT001FilterRepository::findByFaceWT001IdIn,
                FaceWT001FilterEntity::getId,
                FaceWT001FilterEntity::getFaceWT001Id,
                FaceWT001FilterEntity::setFaceWT001);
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
