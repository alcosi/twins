package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldMode;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldRepository;

import java.util.*;
import java.util.function.Function;

/**
 * WT001 create form fields ({@code face_wt001_create_form_field}). Besides the field's own relations, the service
 * owns the field-level data of the draft twins of the forms ({@link FaceWT001CreateFormService#loadDraftTwin(Collection)}):
 * the editability of the twin class fields and the preset values of the form fields. Both are kept right on the
 * draft twin ({@code twinFieldEditability}, {@code fieldValuesKit} keyed by twin class field id) — the way a twin
 * carries them in the create flow.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormFieldService extends FaceMultiVariantsService<FaceWT001CreateFormFieldEntity> {
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final TwinClassFieldService twinClassFieldService;
    private final FaceWT001CreateFormService faceWT001CreateFormService;
    private final TwinService twinService;
    private final FeaturerService featurerService;

    @Override
    public CrudRepository<FaceWT001CreateFormFieldEntity, UUID> entityRepository() {
        return faceWT001CreateFormFieldRepository;
    }

    @Override
    public Function<FaceWT001CreateFormFieldEntity, UUID> entityGetIdFunction() {
        return FaceWT001CreateFormFieldEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001CreateFormFieldEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001CreateFormFieldEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001CreateFormFieldEntity> getVariants(UUID faceWT001CreateFormId) {
        return faceWT001CreateFormFieldRepository.findByFaceWT001CreateFormIdAndActiveTrue(faceWT001CreateFormId);
    }

    public void loadFaceWT001CreateForms(FaceWT001CreateFormFieldEntity src) throws ServiceException {
        loadFaceWT001CreateForms(Collections.singletonList(src));
    }

    public void loadFaceWT001CreateForms(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        faceWT001CreateFormService.load(srcCollection,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateForm,
                FaceWT001CreateFormFieldEntity::setFaceWT001CreateForm);
    }

    public void loadTwinClassFields(FaceWT001CreateFormFieldEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001CreateFormFieldEntity::getTwinClassFieldId,
                FaceWT001CreateFormFieldEntity::getTwinClassField,
                FaceWT001CreateFormFieldEntity::setTwinClassField);
    }

    public void loadDraftTwinFields(FaceWT001CreateFormFieldEntity src) throws ServiceException {
        loadDraftTwinFields(Collections.singletonList(src));
    }

    /**
     * Loads the field-level data of the draft twins for the fields — editability of the twin class fields
     * ({@code TwinService.loadFieldEditability}, the create-flow check on the draft twin) and the preset values
     * of the form fields ({@link #evaluatePreset}). The draft twins themselves belong to the form level
     * ({@link FaceWT001CreateFormService#loadDraftTwin(Collection)} — a no-op here after the form level).
     * Idempotent: a field that already has its preset value is skipped, the editability is loaded once per draft.
     */
    public void loadDraftTwinFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        if (srcCollection == null || srcCollection.isEmpty())
            return;
        loadFaceWT001CreateForms(srcCollection); // no-op for the fields that came out of the kit of their form
        KitGroupedObj<FaceWT001CreateFormFieldEntity, UUID, UUID, FaceWT001CreateFormEntity> pendingFields = new KitGroupedObj<>(
                FaceWT001CreateFormFieldEntity::getId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateForm);
        pendingFields.addAll(srcCollection);
        faceWT001CreateFormService.loadDraftTwin(pendingFields.getGroupingObjectMap().values());
        for (FaceWT001CreateFormFieldEntity field : srcCollection) {
            if (getCreateFormFieldPresetValue(field) != null)
                pendingFields.remove(field);
        }
        if (pendingFields.isEmpty())
            return;

        loadTwinClassFields(pendingFields.getList());
        List<ImmutablePair<TwinEntity, List<FaceWT001CreateFormFieldEntity>>> draftTwinFields = new ArrayList<>();
        for (ImmutablePair<FaceWT001CreateFormEntity, List<FaceWT001CreateFormFieldEntity>> formFields : pendingFields.getGroupedList())
            draftTwinFields.add(new ImmutablePair<>(faceWT001CreateFormService.getCreateFormTwinDraftSafe(formFields.getLeft()), formFields.getRight()));
        twinService.loadFieldEditability(draftTwinFields.stream().map(ImmutablePair::getLeft).toList());
        for (ImmutablePair<TwinEntity, List<FaceWT001CreateFormFieldEntity>> draftTwinField : draftTwinFields) {
            TwinEntity draftTwin = draftTwinField.getLeft();
            for (FaceWT001CreateFormFieldEntity field : draftTwinField.getRight()) {
                FieldValue preset = evaluatePreset(draftTwin, field);
                if (preset == null)
                    continue;
                if (draftTwin.getFieldValuesKit() == null)
                    draftTwin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
                draftTwin.getFieldValuesKit().add(preset);
            }
        }
    }

    /**
     * Preset of the form field: its initializer evaluated on the draft twin. No initializer or an empty result
     * means no preset; a failing initializer (wrong value type, missing param, empty head field, ...) is a
     * configuration error — logged and treated as no preset, the widget response is not failed.
     */
    private FieldValue evaluatePreset(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) {
        if (field.getFieldInitializerFeaturerId() == null)
            return null;
        try {
            FieldInitializer<?, ?> initializer = featurerService.getFeaturer(field.getFieldInitializerFeaturerId(), FieldInitializer.class);
            FieldValue value = initializer.tryToInitializeValue(draftTwin, field.getTwinClassField(), field.getFieldInitializerParams());
            return value != null && value.isNotEmpty() ? value : null;
        } catch (Exception e) {
            log.error("create form field preset initialization failed, the field is returned without a preset: {} / twinClassFieldId[{}]",
                    field.logShort(), field.getTwinClassFieldId(), e);
            return null;
        }
    }

    /**
     * Whether the current user can edit the twin class field on a twin of the form class (false for immutable
     * fields as well) — the create-flow check, evaluated on the draft twin. Requires
     * {@link #loadDraftTwinFields(Collection)}.
     */
    public boolean isEditable(FaceWT001CreateFormFieldEntity field) throws ServiceException {
        TwinEntity draftTwin = faceWT001CreateFormService.getCreateFormTwinDraftSafe(field.getFaceWT001CreateForm());
        if (draftTwin.getTwinFieldEditability() == null)
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION,
                    "create form field editability is not loaded in this request for " + field.logShort());
        return Boolean.TRUE.equals(draftTwin.getTwinFieldEditability().get(field.getTwinClassFieldId()));
    }

    /**
     * Mode of the create form field sent to the client: the configured {@link FaceWT001CreateFormFieldMode}, or
     * {@link FaceWT001CreateFormFieldMode#TRANSIENT TRANSIENT} (rendered read-only, not sent) when the current user
     * cannot edit the twin class field ({@link #isEditable}) — the create API rejects any value of such a field, so
     * the client must not send it, whatever is configured (EDITABLE, HIDDEN or IMMUTABLE alike). Requires
     * {@link #loadDraftTwinFields(Collection)}.
     */
    public FaceWT001CreateFormFieldMode getCreateFormFieldMode(FaceWT001CreateFormFieldEntity field) throws ServiceException {
        FaceWT001CreateFormFieldMode mode = field.getMode();
        if (mode != null && mode != FaceWT001CreateFormFieldMode.TRANSIENT && !isEditable(field))
            return FaceWT001CreateFormFieldMode.TRANSIENT;
        return mode;
    }

    /**
     * Preset value of the create form field, null when the field has none (see {@link #evaluatePreset}).
     * Serialized to a string by the mapper — the string form of the twin field values.
     */
    public FieldValue getCreateFormFieldPresetValue(FaceWT001CreateFormFieldEntity field) throws ServiceException {
        Kit<FieldValue, UUID> presetValues = faceWT001CreateFormService.getCreateFormTwinDraftSafe(field.getFaceWT001CreateForm()).getFieldValuesKit();
        return presetValues != null ? presetValues.get(field.getTwinClassFieldId()) : null;
    }
}
