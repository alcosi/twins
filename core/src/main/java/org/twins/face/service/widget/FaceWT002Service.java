package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.service.face.FacePointedService;
import org.twins.face.dao.widget.wt002.FaceWT002Entity;
import org.twins.face.dao.widget.wt002.FaceWT002Repository;
import org.twins.face.domain.widget.wt002.FaceWT002Config;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT002Service extends FacePointedService<FaceWT002Entity, FaceWT002Config> {
    private final FaceWT002Repository faceWT002Repository;
    private final FaceWT002ButtonService faceWT002ButtonService;

    @Override
    public CrudRepository<FaceWT002Entity, UUID> entityRepository() {
        return faceWT002Repository;
    }

    @Override
    public Function<FaceWT002Entity, UUID> entityGetIdFunction() {
        return FaceWT002Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT002Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT002Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT002Entity> getVariants(UUID of) {
        return faceWT002Repository.findByFaceId(of);
    }

    /**
     * Resolves the WT002 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row with its button rows valid for the twin. The widget mapper receives it ready and
     * evaluates nothing.
     */
    public FaceWT002Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceConfigPointed<FaceWT002Entity> faceConfigRootPointed = findPointedFace(faceId, currentTwinId);
        FaceWT002Entity widget = faceConfigRootPointed.getConfigEntity();
        faceWT002ButtonService.loadButtons(widget);
        FaceWT002Config config = new FaceWT002Config();
        config.setButtons(faceWT002ButtonService.filterVariants(widget.getButtons()));
        config.setConfigEntity(widget);
        config.setTargetTwin(faceConfigRootPointed.getTargetTwin());
        return config;
    }
    @Override
    public FaceWT002Config createConfig() {
        return new FaceWT002Config();
    }
}
