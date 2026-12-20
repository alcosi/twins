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
import org.twins.face.dao.widget.wt001.FaceWT001GroupingEntity;
import org.twins.face.dao.widget.wt001.FaceWT001GroupingRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001GroupingService extends FaceMultiVariantsService<FaceWT001GroupingEntity> {
    private final FaceWT001GroupingRepository faceWT001GroupingRepository;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT001GroupingEntity, UUID> entityRepository() {
        return faceWT001GroupingRepository;
    }

    @Override
    public Function<FaceWT001GroupingEntity, UUID> entityGetIdFunction() {
        return FaceWT001GroupingEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001GroupingEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001GroupingEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001GroupingEntity> getVariants(UUID faceWT001Id) {
        return faceWT001GroupingRepository.findByFaceWT001IdAndActiveTrue(faceWT001Id);
    }

    public void loadGroupings(FaceWT001Entity src) {
        loadGroupings(Collections.singletonList(src));
    }

    public void loadGroupings(Collection<FaceWT001Entity> srcList) {
        loadKit(srcList,
                FaceWT001Entity::getId,
                FaceWT001Entity::getGroupings,
                FaceWT001Entity::setGroupings,
                faceWT001GroupingRepository::findByFaceWT001IdInAndActiveTrue,
                FaceWT001GroupingEntity::getId,
                FaceWT001GroupingEntity::getFaceWT001Id,
                FaceWT001GroupingEntity::setFaceWT001);
    }

    public void loadTwinClassFields(FaceWT001GroupingEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001GroupingEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001GroupingEntity::getTwinClassFieldId,
                FaceWT001GroupingEntity::getTwinClassField,
                FaceWT001GroupingEntity::setTwinClassField);
    }
}
