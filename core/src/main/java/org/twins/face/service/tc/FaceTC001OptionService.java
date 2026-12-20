package org.twins.face.service.tc;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.twinpointer.TwinPointerService;
import org.twins.face.dao.tc.tc001.FaceTC001OptionEntity;
import org.twins.face.dao.tc.tc001.FaceTC001OptionRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceTC001OptionService extends FaceVariantsService<FaceTC001OptionEntity> {
    private final FaceTC001OptionRepository facetTC001OptionRepository;
    private final TwinPointerService twinPointerService;

    @Override
    public List<FaceTC001OptionEntity> getVariants(UUID of) {
        return facetTC001OptionRepository.findByFaceTC001IdAndActiveTrue(of);
    }

    @Override
    public CrudRepository<FaceTC001OptionEntity, UUID> entityRepository() {
        return facetTC001OptionRepository;
    }

    @Override
    public Function<FaceTC001OptionEntity, UUID> entityGetIdFunction() {
        return FaceTC001OptionEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceTC001OptionEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceTC001OptionEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadHeadTwinPointers(FaceTC001OptionEntity src) throws ServiceException {
        loadHeadTwinPointers(Collections.singletonList(src));
    }

    public void loadHeadTwinPointers(Collection<FaceTC001OptionEntity> srcCollection) throws ServiceException {
        twinPointerService.load(srcCollection,
                FaceTC001OptionEntity::getHeadTwinPointerId,
                FaceTC001OptionEntity::getHeadTwinPointer,
                FaceTC001OptionEntity::setHeadTwinPointer);
    }
}
