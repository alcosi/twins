package org.twins.face.service.tc;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.tc.tc001.FaceTC001Entity;
import org.twins.face.dao.tc.tc001.FaceTC001OptionEntity;
import org.twins.face.dao.tc.tc001.FaceTC001OptionRepository;
import org.twins.face.dao.tc.tc001.FaceTC001Repository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceTC001Service extends FaceVariantsService<FaceTC001Entity> {
    private final FaceTC001Repository faceTC001Repository;
    private final FaceService faceService;
    private final ResourceService resourceService;
    private final FaceTC001OptionRepository faceTC001OptionRepository;

    @Override
    public CrudRepository<FaceTC001Entity, UUID> entityRepository() {
        return faceTC001Repository;
    }

    @Override
    public Function<FaceTC001Entity, UUID> entityGetIdFunction() {
        return FaceTC001Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceTC001Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceTC001Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceTC001Entity> getVariants(UUID of) {
        return faceTC001Repository.findByFaceId(of);
    }

    public void loadFace(FaceTC001Entity src) throws ServiceException {
        loadFace(Collections.singletonList(src));
    }

    public void loadFace(Collection<FaceTC001Entity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FaceTC001Entity::getFaceId,
                FaceTC001Entity::getFace,
                FaceTC001Entity::setFace);
    }

    public void loadIconResources(FaceTC001Entity src) throws ServiceException {
        loadIconResources(Collections.singletonList(src));
    }

    public void loadIconResources(Collection<FaceTC001Entity> srcCollection) throws ServiceException {
        resourceService.load(srcCollection,
                FaceTC001Entity::getIconResourceId,
                FaceTC001Entity::getIconResource,
                FaceTC001Entity::setIconResource);
    }

    public void loadOptions(FaceTC001Entity src) {
        loadOptions(Collections.singletonList(src));
    }

    public void loadOptions(Collection<FaceTC001Entity> srcList) {
        loadKit(srcList,
                FaceTC001Entity::getId,
                FaceTC001Entity::getOptions,
                FaceTC001Entity::setOptions,
                faceTC001OptionRepository::findByFaceTC001IdInAndActiveTrue,
                FaceTC001OptionEntity::getId,
                FaceTC001OptionEntity::getFaceTC001Id,
                FaceTC001OptionEntity::setFaceTC001);
    }
}
