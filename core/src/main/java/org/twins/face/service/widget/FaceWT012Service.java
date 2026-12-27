package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceService;
import org.twins.face.dao.widget.wt012.FaceWT012Entity;
import org.twins.face.dao.widget.wt012.FaceWT012Repository;
import org.twins.face.domain.widget.wt012.FaceWT012Config;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT012Service extends FacePointedService<FaceWT012Entity, FaceWT012Config> {

    private final FaceWT012Repository faceWT012Repository;
    private final FaceService faceService;

    @Override
    public CrudRepository<FaceWT012Entity, UUID> entityRepository() {
        return faceWT012Repository;
    }

    @Override
    public Function<FaceWT012Entity, UUID> entityGetIdFunction() {
        return FaceWT012Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT012Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT012Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT012Entity> getVariants(UUID of) {
        return faceWT012Repository.findByFaceId(of);
    }

    /**
     * Resolves the WT012 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row. The widget carries no request data of its own, so the config is the pointed part
     * alone. The widget mapper receives it ready and evaluates nothing.
     */
    public FaceWT012Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        return findPointedFace(faceId, currentTwinId);
    }

    @Override
    public FaceWT012Config createConfig() {
        return new FaceWT012Config();
    }
}
