package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.featurer.space.finder.SpaceRoleFinderRequested;
import org.twins.core.featurer.space.finder.SpaceRoleUserFinder;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceSearchContextService;
import org.twins.core.service.face.FaceService;
import org.twins.face.dao.widget.wt013.FaceWT013Entity;
import org.twins.face.dao.widget.wt013.FaceWT013Repository;
import org.twins.face.domain.widget.wt013.FaceWT013Config;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT013Service extends FacePointedService<FaceWT013Entity, FaceWT013Config> {

    private final FaceWT013Repository faceWT013Repository;
    private final FaceService faceService;
    private final FaceSearchContextService faceSearchContextService;

    @Override
    public CrudRepository<FaceWT013Entity, UUID> entityRepository() {
        return faceWT013Repository;
    }

    @Override
    public Function<FaceWT013Entity, UUID> entityGetIdFunction() {
        return FaceWT013Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT013Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT013Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT013Entity> getVariants(UUID of) {
        return faceWT013Repository.findByFaceId(of);
    }

    /**
     * Resolves the WT013 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row with the search params of its three configured searches — the members search and
     * the role options search carry the pointed twin restriction, the user options search context is assembled
     * alongside them; each overlaid with the values of its configured search context
     * ({@code face_wt013.space_role_user_search_context_id} / {@code space_role_search_context_id} /
     * {@code user_search_context_id}) when there is one; the FE re-sends all maps as the search params
     * without assembling anything itself. The widget mapper receives it ready and evaluates nothing.
     */
    public FaceWT013Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceWT013Config config = findPointedFace(faceId, currentTwinId);
        config
                .setSpaceRoleUserSearchParams(faceSearchContextService.merge(
                        config.getConfigEntity().getSpaceRoleUserSearchContextId(),
                        Map.of(SpaceRoleUserFinder.PARAM_TWIN_ID, config.getTargetTwin().getId().toString())))
                .setSpaceRoleSearchParams(faceSearchContextService.merge(
                        config.getConfigEntity().getSpaceRoleSearchContextId(),
                        Map.of(SpaceRoleFinderRequested.PARAM_TWIN_ID, config.getTargetTwin().getId().toString())))
                .setUserSearchParams(faceSearchContextService.merge(
                        config.getConfigEntity().getUserSearchContextId(),
                        Map.of()));
        return config;
    }

    @Override
    public FaceWT013Config createConfig() {
        return new FaceWT013Config();
    }
}
