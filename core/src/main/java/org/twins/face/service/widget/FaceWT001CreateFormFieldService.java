package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;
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
 * <p>
 * The head of the created twin is served as a regular field row on the system twin class field {@code base_head}
 * ({@code SystemIds.TwinClassField.Base.HEAD_ID}): a configured row carries the full field config, and when there
 * is none, {@link #getCreateFormFields} appends a shadow row ({@link #appendHeadShadowField}). The head preset
 * always comes from the form head pointer (the head of the draft twin, {@link #seedHeadFieldPresets}) — no
 * {@code FieldInitializer} produces a link value.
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
     * The fields of the form for rendering: the variants valid for the twin, sorted by order
     * ({@code filterVariantsSorted}), plus {@link #appendHeadShadowField the head shadow field} — the head of
     * the created twin reaches the client as a regular field DTO on the system field {@code base_head}
     * (its {@code presetValue}), not as a separate attribute of the form. Requires the fields kit
     * ({@link FaceWT001CreateFormService#loadFields}) and the draft twin
     * ({@link FaceWT001CreateFormService#loadDraftTwin}) of the form.
     */
    public List<FaceWT001CreateFormFieldEntity> getCreateFormFields(FaceWT001CreateFormEntity form) throws ServiceException {
        List<FaceWT001CreateFormFieldEntity> configuredFields = filterVariantsSorted(form.getFields());
        List<FaceWT001CreateFormFieldEntity> fields = configuredFields != null ? configuredFields : new ArrayList<>();
        appendHeadShadowField(form, fields);
        return fields;
    }

    /**
     * Appends a shadow {@code base_head} ({@code SystemIds.TwinClassField.Base.HEAD_ID}) field row when the
     * form's draft twin has a head (the form head pointer) and the form configures no head row of its own —
     * the rendered form then always carries the head, with the default mode ({@code EDITABLE}, downgraded to
     * {@code TRANSIENT} by the effective-mode rule when the user cannot edit the field). The shadow is a
     * rendering artifact of THIS list only: never stored, never put into the cacheable fields kit of the form
     * (it depends on the request context). A configured head row suppresses it and carries the full config
     * instead — mode, {@code searchId} and a chain create form binding (a chain form can reference only a
     * stored row).
     */
    private void appendHeadShadowField(FaceWT001CreateFormEntity form, List<FaceWT001CreateFormFieldEntity> fields) throws ServiceException {
        if (faceWT001CreateFormService.getCreateFormTwinDraftSafe(form).getHeadTwinId() == null)
            return;
        for (FaceWT001CreateFormFieldEntity field : fields)
            if (SystemIds.TwinClassField.Base.HEAD_ID.equals(field.getTwinClassFieldId()))
                return;
        FaceWT001CreateFormFieldEntity headField = new FaceWT001CreateFormFieldEntity()
                .setId(UuidUtils.generate())
                .setFaceWT001CreateFormId(form.getId())
                .setFaceWT001CreateForm(form)
                .setTwinClassFieldId(SystemIds.TwinClassField.Base.HEAD_ID)
                .setOrder(Integer.MIN_VALUE) // the head leads the form
                .setForceRequired(Boolean.TRUE) // the class requires the head - that is why the draft has one
                .setMode(FaceWT001CreateFormFieldMode.EDITABLE)
                .setActive(Boolean.TRUE);
        loadTwinClassFields(headField); // the label fallback and the preset machinery need the class field
        fields.addFirst(headField);
    }

    /**
     * Loads the field-level data of the draft twins for the fields — editability of the twin class fields
     * ({@code TwinService.loadFieldEditability}, the create-flow check on the draft twin) and the preset values
     * of the form fields ({@link #evaluatePreset}). The draft twins themselves belong to the form level
     * ({@link FaceWT001CreateFormService#loadDraftTwin(Collection)} — a no-op here after the form level).
     * The head field rows (configured or shadow) are seeded from the head of their draft twin first
     * ({@link #seedHeadFieldPresets}) and never go through the initializer evaluation. Idempotent: a field
     * that already has its preset value is skipped, the editability is loaded once per draft.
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
        Collection<FaceWT001CreateFormEntity> forms = new ArrayList<>(pendingFields.getGroupingObjectMap().values());
        faceWT001CreateFormService.loadDraftTwin(forms);
        for (FaceWT001CreateFormFieldEntity field : srcCollection) {
            if (getCreateFormFieldPresetValue(field) != null)
                pendingFields.remove(field);
        }
        if (pendingFields.isEmpty())
            return;

        loadTwinClassFields(pendingFields.getList());
        seedHeadFieldPresets(pendingFields);
        List<TwinEntity> draftTwins = new ArrayList<>();
        for (FaceWT001CreateFormEntity form : forms)
            draftTwins.add(faceWT001CreateFormService.getCreateFormTwinDraftSafe(form));
        twinService.loadFieldEditability(draftTwins); // the drafts of all the forms, head-only ones included
        for (ImmutablePair<FaceWT001CreateFormEntity, List<FaceWT001CreateFormFieldEntity>> formFields : pendingFields.getGroupedList()) {
            TwinEntity draftTwin = faceWT001CreateFormService.getCreateFormTwinDraftSafe(formFields.getLeft());
            for (FaceWT001CreateFormFieldEntity field : formFields.getRight()) {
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
     * Seeds the preset of the head field rows — the rows on the system twin class field {@code base_head}
     * ({@code SystemIds.TwinClassField.Base.HEAD_ID}, a configured row or the shadow one) — from the head of
     * the form's draft twin (the form head pointer): no {@code FieldInitializer} produces a link value, the
     * pointer is the head preset source. The value lands in the draft's field values kit, so the row is
     * served by the regular preset machinery ({@link #getCreateFormFieldPresetValue}) and is removed from
     * the initializer evaluation. A draft without a head (no pointer, the pointer resolves to no twin, the
     * class requires none) leaves the row without a preset.
     */
    private void seedHeadFieldPresets(KitGroupedObj<FaceWT001CreateFormFieldEntity, UUID, UUID, FaceWT001CreateFormEntity> pendingFields) throws ServiceException {
        for (FaceWT001CreateFormFieldEntity field : new ArrayList<>(pendingFields.getList())) {
            if (!SystemIds.TwinClassField.Base.HEAD_ID.equals(field.getTwinClassFieldId()))
                continue;
            pendingFields.remove(field); // the head preset never comes from an initializer
            TwinEntity draftTwin = faceWT001CreateFormService.getCreateFormTwinDraftSafe(field.getFaceWT001CreateForm());
            TwinEntity headTwin = draftTwin.getHeadTwin();
            if (headTwin == null)
                continue;
            FieldValueLinkSingle headPreset = new FieldValueLinkSingle(field.getTwinClassField()).setValue(headTwin);
            headPreset.setSystemInitialized(true);
            if (draftTwin.getFieldValuesKit() == null)
                draftTwin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
            draftTwin.getFieldValuesKit().add(headPreset);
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
