package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.featurer.classfield.filter.FieldFilter;
import org.twins.core.featurer.classfield.finder.FieldFinder;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceSearchContextService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;
import org.twins.face.dao.widget.wt006.FaceWT006Entity;
import org.twins.face.dao.widget.wt006.FaceWT006Repository;
import org.twins.face.domain.widget.wt006.FaceWT006Config;
import org.twins.face.domain.widget.wt006.FaceWT006TwinClassField;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT006Service extends FacePointedService<FaceWT006Entity, FaceWT006Config> {
    private final FaceWT006Repository faceWT006Repository;
    private final FeaturerService featurerService;
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final FaceService faceService;
    private final FaceSearchContextService faceSearchContextService;

    @Override
    public CrudRepository<FaceWT006Entity, UUID> entityRepository() {
        return faceWT006Repository;
    }

    @Override
    public Function<FaceWT006Entity, UUID> entityGetIdFunction() {
        return FaceWT006Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT006Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT006Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT006Entity> getVariants(UUID faceId) {
        return faceWT006Repository.findByFaceId(faceId);
    }

    /**
     * Resolves the WT006 widget config for the current request context — the model the widget mappers convert:
     * the pointed config row with its field rows, resolved by the field search of the widget against the target
     * twin. The search params are the pointed twin / twin class restriction overlaid with the values of the
     * widget's configured search context ({@code face_wt006.twin_class_field_search_context_id}) when there is
     * one — the same effective params run the field search here and travel to the FE as the map to re-send.
     * The target twin is loaded here whatever the twin show mode of the request says: the field search reads it
     * even when the twin is not added as a related object. The widget mappers receive the config ready and
     * evaluate nothing.
     */
    public FaceWT006Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceWT006Config config = findPointedFace(faceId, currentTwinId);
        Map<String, String> searchParams = faceSearchContextService.merge(
                config.getConfigEntity().getTwinClassFieldSearchContextId(),
                Map.of(
                        FieldFinder.PARAM_CURRENT_TWIN_ID, config.getTargetTwin().getId().toString(),
                        FieldFinder.PARAM_CURRENT_TWIN_CLASS_ID, config.getTargetTwin().getTwinClassId().toString()));
        config
                .setTwinClassFieldSearchParams(searchParams)
                .setFields(loadFields(config, searchParams));
        return config;
    }

    public List<FaceWT006TwinClassField> loadFields(FaceConfigPointed<FaceWT006Entity> faceConfigRootPointed, Map<String, String> params) throws ServiceException {
        List<TwinClassFieldEntity> fields = twinClassFieldSearchConfigService.findConfigured(faceConfigRootPointed.getConfigEntity().getTwinClassFieldSearchId(), params, null, SimplePagination.FRIENDLY).getList();

        Set<UUID> editableFieldIds = null;

        if (faceConfigRootPointed.getConfigEntity().getFieldFilterFeaturerId() != null) {
            FieldFilter fieldFilter = featurerService.getFeaturer(faceConfigRootPointed.getConfigEntity().getFieldFilterFeaturerId(), FieldFilter.class);
            Kit<TwinClassFieldEntity, UUID> fieldsKit = fieldFilter.filterFields(faceConfigRootPointed.getConfigEntity().getFieldFilterParams(), fields, faceConfigRootPointed.getTargetTwin());
            editableFieldIds = fieldsKit.getIdSetSafe();
        }

        List<FaceWT006TwinClassField> result = new ArrayList<>(fields.size());
        int order = 0;

        for (TwinClassFieldEntity field : fields) {
            boolean isEditable = editableFieldIds == null || editableFieldIds.contains(field.getId());

            result.add(new FaceWT006TwinClassField(field, isEditable, ++order));
        }

        return result;
    }
    @Override
    public FaceWT006Config createConfig() {
        return new FaceWT006Config();
    }
}
