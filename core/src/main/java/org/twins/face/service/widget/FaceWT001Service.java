package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.context.ContextService;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceService;
import org.twins.face.dao.widget.wt001.FaceWT001ColumnRepository;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dao.widget.wt001.FaceWT001Repository;
import org.twins.face.domain.widget.wt001.FaceWT001Config;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001Service extends FacePointedService<FaceWT001Entity, FaceWT001Config> {
    private final FaceWT001Repository faceWT001Repository;
    private final FaceWT001ColumnRepository faceWT001ColumnRepository;
    private final FaceService faceService;
    private final ContextService contextService;
    private final FaceWT001ColumnService faceWT001ColumnService;
    private final FaceWT001GroupingService faceWT001GroupingService;
    private final FaceWT001FilterFormService faceWT001FilterFormService;
    private final FaceWT001CreateFormService faceWT001CreateFormService;

    @Override
    public CrudRepository<FaceWT001Entity, UUID> entityRepository() {
        return faceWT001Repository;
    }

    @Override
    public Function<FaceWT001Entity, UUID> entityGetIdFunction() {
        return FaceWT001Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT001Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001Entity> getVariants(UUID of) {
        return faceWT001Repository.findByFaceId(of);
    }

    /**
     * Resolves the WT001 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row with its search params, its columns, its groupings, its filter forms and its create
     * forms, everything valid for the twin. The widget mapper receives it ready and evaluates nothing.
     */
    public FaceWT001Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceConfigPointed<FaceWT001Entity> faceConfigRootPointed = findPointedFace(faceId, currentTwinId);
        FaceWT001Entity widget = faceConfigRootPointed.getConfigEntity();
        FaceWT001Config config = new FaceWT001Config();
        config.setConfigEntity(widget);
        config.setTargetTwin(faceConfigRootPointed.getTargetTwin());
        loadSearchParams(List.of(config));
        faceWT001ColumnService.loadColumns(widget);
        faceWT001GroupingService.loadGroupings(widget);
        faceWT001FilterFormService.loadFilterForms(widget);
        return config
                .setColumns(faceWT001ColumnService.filterVariantsSorted(widget.getColumns()))
                .setGroupings(faceWT001GroupingService.filterVariantsSorted(widget.getGroupings()))
                .setFilterForms(faceWT001FilterFormService.getFilterFormConfigs(widget))
                .setCreateForms(faceWT001CreateFormService.getCreateFormConfigs(widget));
    }

    public void loadModalFaces(FaceWT001Entity src) throws ServiceException {
        loadModalFaces(Collections.singletonList(src));
    }

    public void loadModalFaces(Collection<FaceWT001Entity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FaceWT001Entity::getModalFaceId,
                FaceWT001Entity::getModalFace,
                FaceWT001Entity::setModalFace);
    }

    /**
     * Collects the search params of the widgets' contexts ({@code face_wt001.context_id}) for the current request
     * twin — one {@code collectContextsForTwin} call for the whole collection (collector configs shared by several
     * widgets run once) — and sets them on every config. A widget without a context keeps null; a context that
     * collected nothing gives an empty map.
     */
    public void loadSearchParams(Collection<FaceWT001Config> srcCollection) throws ServiceException {
        Set<UUID> contextIds = new HashSet<>();
        for (FaceWT001Config src : srcCollection) {
            if (src.getConfigEntity().getContextId() != null) {
                contextIds.add(src.getConfigEntity().getContextId());
            }
        }
        if (contextIds.isEmpty()) {
            return;
        }
        TwinEntity currentTwin = faceService.getRequestFacePointers().getCurrentTwin();
        if (currentTwin == null) {
            throw new ServiceException(ErrorCodeTwins.POINTER_ON_NULL, "configured search context requires a current twin");
        }
        Map<UUID, Map<String, String>> searchParamsByContextId = contextService.collectContextsForTwin(contextIds, currentTwin);
        for (FaceWT001Config src : srcCollection) {
            UUID contextId = src.getConfigEntity().getContextId();
            if (contextId != null) {
                src.setSearchParams(searchParamsByContextId.getOrDefault(contextId, Map.of()));
            }
        }
    }
    @Override
    public FaceWT001Config createConfig() {
        return new FaceWT001Config();
    }
}
