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
import org.twins.face.dao.widget.wt008.FaceWT008Entity;
import org.twins.face.dao.widget.wt008.FaceWT008Repository;
import org.twins.face.domain.widget.wt008.FaceWT008Config;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT008Service extends FacePointedService<FaceWT008Entity, FaceWT008Config> {

    private final FaceWT008Repository faceWT008Repository;
    private final FaceService faceService;

    @Override
    public CrudRepository<FaceWT008Entity, UUID> entityRepository() {
        return faceWT008Repository;
    }

    @Override
    public Function<FaceWT008Entity, UUID> entityGetIdFunction() {
        return FaceWT008Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT008Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT008Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT008Entity> getVariants(UUID of) {
        return faceWT008Repository.findByFaceId(of);
    }
    /**
     * Resolves the WT008 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row. The widget carries no request data of its own, so the config is the pointed part
     * alone. The widget mapper receives it ready and evaluates nothing.
     */
    public FaceWT008Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        return findPointedFace(faceId, currentTwinId);
    }

    @Override
    public FaceWT008Config createConfig() {
        return new FaceWT008Config();
    }
}
