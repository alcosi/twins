package org.twins.face.service.tc;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.tc.tc001.FaceTC001Entity;
import org.twins.face.dao.tc.tc001.FaceTC001OptionEntity;
import org.twins.face.dao.tc.tc001.FaceTC001OptionRepository;
import org.twins.face.dao.tc.tc001.FaceTC001Repository;
import org.twins.face.domain.tc.tc001.FaceTC001Config;
import org.twins.face.domain.tc.tc001.FaceTC001OptionConfig;

import java.util.*;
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
    private final FaceTC001OptionService faceTC001OptionService;
    private final FaceTwinPointerService faceTwinPointerService;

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

    /**
     * Resolves the TC001 widget variant for the current request context — the model the widget mapper converts:
     * the config row with its option rows valid for the twin, each with its head twin resolved by the pointer
     * (a distinct pointer is resolved once per request).
     */
    public FaceTC001Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceTC001Entity widget = findSingleVariant(faceId, currentTwinId);
        loadOptions(widget);
        List<FaceTC001OptionEntity> validOptions = faceTC001OptionService.filterVariants(widget.getOptions());
        List<FaceTC001OptionConfig> optionConfigs = new ArrayList<>(validOptions.size());
        for (FaceTC001OptionEntity option : validOptions) {
            TwinEntity headTwin = option.getHeadTwinPointerId() == null ? null : faceTwinPointerService.getPointer(option.getHeadTwinPointerId());
            optionConfigs.add(new FaceTC001OptionConfig()
                    .setConfig(option)
                    .setHeadTwin(headTwin));
        }
        return new FaceTC001Config()
                .setConfig(widget)
                .setOptions(optionConfigs);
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
