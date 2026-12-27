package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.featurer.comment.finder.CommentFinder;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceSearchContextService;
import org.twins.core.service.face.FaceService;
import org.twins.face.dao.widget.wt008.FaceWT008Entity;
import org.twins.face.dao.widget.wt008.FaceWT008Repository;
import org.twins.face.domain.widget.wt008.FaceWT008Config;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT008Service extends FacePointedService<FaceWT008Entity, FaceWT008Config> {

    private final FaceWT008Repository faceWT008Repository;
    private final FaceService faceService;
    private final FaceSearchContextService faceSearchContextService;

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
     * the pointed config row with the search params of the comment search — the pointed twin restriction is
     * applied here by the backend, overlaid with the values of the widget's configured search context
     * ({@code face_wt008.twin_comment_search_context_id}) when there is one; the FE re-sends the map as the
     * search params without assembling anything itself. The widget mapper receives it ready and evaluates
     * nothing.
     */
    public FaceWT008Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceWT008Config config = findPointedFace(faceId, currentTwinId);
        config.setTwinCommentSearchParams(faceSearchContextService.merge(
                config.getConfigEntity().getTwinCommentSearchContextId(),
                Map.of(CommentFinder.PARAM_CURRENT_TWIN_ID, config.getTargetTwin().getId().toString())));
        return config;
    }

    @Override
    public FaceWT008Config createConfig() {
        return new FaceWT008Config();
    }
}
