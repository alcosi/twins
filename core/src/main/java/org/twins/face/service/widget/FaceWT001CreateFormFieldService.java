package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.twin.TwinFieldService;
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
 * <p>
 * The head of the created twin is a regular CONFIGURED field row on the system twin class field {@code base_head}
 * ({@code SystemIds.TwinClassField.Base.HEAD_ID}) with the {@code FieldInitializerRootTwin} initializer and the
 * row's {@code field_initializer_root_twin_pointer_id} pointer: the resolved root twin becomes the head of the
 * draft twin (written and read through {@link TwinFieldService#setFieldValue} / {@link TwinFieldService#getFieldValue}
 * — the value lives in the twin's head, not in the field values kit; {@link #loadDraftTwinFields} evaluates the
 * head row of a form first, before the sibling presets and the editability check that read the head); the row's
 * {@code mode} / {@code searchId} / chain create form binding are the regular field row config.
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
    private final TwinFieldService twinFieldService;
    private final FaceTwinPointerService faceTwinPointerService;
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

    /**
     * Loads the field-level data of the draft twins for the fields — the preset values of the form fields
     * ({@link #evaluatePreset}) and the editability of the twin class fields
     * ({@code TwinService.loadFieldEditability}, the create-flow check on the draft twin). The draft twins
     * themselves belong to the form level ({@link FaceWT001CreateFormService#loadDraftTwin(Collection)} — a
     * no-op here after the form level). Idempotent: a field that already has its preset value is skipped,
     * the editability is loaded once per draft.
     * <p>
     * The order inside the call follows the dependencies on the draft twin's head, as in
     * {@code TwinService.createTwins} (the head, then the permission checks). Within a form the head field
     * row ({@code base_head}) is applied first: its preset becomes the head of the draft twin
     * ({@link TwinFieldService#setFieldValue}), which the sibling presets read ({@code FieldInitializerHead}
     * copies a value from the head). The editability is loaded after all the presets: the draft took the
     * permission schema of its head. The head row is applied like any other row of the call — which is why
     * the method is always given ALL the field rows of a form valid for the twin: the form mapper is the only
     * caller ({@code FaceWT001CreateFormRestDTOMapper} maps the fields itself, there is no field mapper), so
     * a single row is never converted on its own and the head row is always in the same call as the rows whose
     * presets read it. More than one head row valid for the twin is a configuration error, the last one
     * applied wins.
     */
    public void loadDraftTwinFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        if (srcCollection == null || srcCollection.isEmpty())
            return;
        loadFaceWT001CreateForms(srcCollection); // no-op for the fields that came out of the kit of their form
        Map<UUID, FaceWT001CreateFormEntity> formsById = new LinkedHashMap<>();
        for (FaceWT001CreateFormFieldEntity field : srcCollection)
            formsById.putIfAbsent(field.getFaceWT001CreateFormId(), field.getFaceWT001CreateForm());
        faceWT001CreateFormService.loadDraftTwin(formsById.values());
        KitGroupedObj<FaceWT001CreateFormFieldEntity, UUID, UUID, FaceWT001CreateFormEntity> neadProccess = new KitGroupedObj<>(
                FaceWT001CreateFormFieldEntity::getId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateForm);
        for (FaceWT001CreateFormFieldEntity field : srcCollection) {
            if (getCreateFormFieldPresetValue(field) == null)
                neadProccess.add(field);
        }
        if (neadProccess.isEmpty())
            return;

        loadTwinClassFields(neadProccess.getList());
        for (ImmutablePair<FaceWT001CreateFormEntity, List<FaceWT001CreateFormFieldEntity>> formFields : neadProccess.getGroupedList()) {
            TwinEntity draftTwin = faceWT001CreateFormService.getCreateFormTwinDraftSafe(formFields.getLeft());
            // the head row leads (the sort is stable): its preset becomes the head of the draft twin, which the sibling presets read
            List<FaceWT001CreateFormFieldEntity> fields = new ArrayList<>(formFields.getRight());
            fields.sort(Comparator.comparingInt(field -> SystemIds.TwinClassField.Base.HEAD_ID.equals(field.getTwinClassFieldId()) ? 0 : 1));
            for (FaceWT001CreateFormFieldEntity field : fields)
                applyDraftTwinPreset(draftTwin, field);
        }
        List<TwinEntity> draftTwins = new ArrayList<>();
        for (FaceWT001CreateFormEntity form : formsById.values())
            draftTwins.add(faceWT001CreateFormService.getCreateFormTwinDraftSafe(form));
        twinService.loadFieldEditability(draftTwins); // last: a head landed by a head row preset switched the draft to the head's permission schema
    }

    /**
     * Evaluates the field preset ({@link #evaluatePreset}) and applies it to the draft twin
     * ({@link TwinFieldService#setFieldValue}) — the head row alike: its link value goes into the twin's
     * head, not into the field values kit. A preset that cannot be applied is logged and skipped — the
     * field is returned without a preset, the widget response is not failed.
     */
    private void applyDraftTwinPreset(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) {
        FieldValue preset = evaluatePreset(draftTwin, field);
        if (preset == null)
            return;
        try {
            twinFieldService.setFieldValue(draftTwin, preset);
        } catch (Exception e) {
            log.error("create form field preset cannot be applied, the field is returned without a preset: {} / twinClassFieldId[{}]",
                    field.logShort(), field.getTwinClassFieldId(), e);
        }
    }

    /**
     * Preset of the form field: its initializer evaluated on the draft twin, with the root twin of the flow —
     * the twin the row's {@code field_initializer_root_twin_pointer_id} pointer resolves against the request
     * twin (null when the row configures no pointer). No initializer or an empty result means no preset; a
     * failing initializer (wrong value type, missing param or root twin, ...) is a configuration error —
     * logged and treated as no preset, the widget response is not failed.
     */
    private FieldValue evaluatePreset(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) {
        if (field.getFieldInitializerFeaturerId() == null)
            return null;
        try {
            FieldInitializer<?, ?> initializer = featurerService.getFeaturer(field.getFieldInitializerFeaturerId(), FieldInitializer.class);
            TwinEntity rootTwin = field.getFieldInitializerRootTwinPointerId() != null
                    ? faceTwinPointerService.getPointer(field.getFieldInitializerRootTwinPointerId())
                    : null;
            FieldValue value = initializer.tryToInitializeValue(draftTwin, rootTwin, field.getTwinClassField(), field.getFieldInitializerParams());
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
     * Preset value of the create form field, null when the field has none. Read through the smart
     * {@link TwinFieldService#getFieldValue}: a base field is served by the twin itself — the head row reads
     * the twin's head (set by the head row preset of {@link #loadDraftTwinFields(Collection)}), a dynamic field reads the draft's field values kit
     * (the initializer presets of {@link #loadDraftTwinFields}). A dynamic field before anything was evaluated
     * in this request (null kit) short-circuits to no preset instead: {@code getFieldValue} would deserialize
     * it from the field's own storage slice — a per-storage read against the transient draft that can only
     * come back empty. Serialized to a string by the mapper — the string form of the twin field values.
     */
    public FieldValue getCreateFormFieldPresetValue(FaceWT001CreateFormFieldEntity field) throws ServiceException {
        loadTwinClassFields(field);
        TwinEntity draftTwin = faceWT001CreateFormService.getCreateFormTwinDraftSafe(field.getFaceWT001CreateForm());
        if (draftTwin.getFieldValuesKit() == null && !field.getTwinClassField().isBaseField())
            return null; // nothing evaluated in this request yet — no storage reads against the transient draft
        FieldValue value = twinFieldService.getFieldValue(draftTwin, field.getTwinClassField());
        return value != null && value.isNotEmpty() ? value : null;
    }
}
