package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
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
import org.twins.core.service.face.FaceSearchContextService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.twin.TwinFieldService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldMode;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldRepository;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormFieldConfig;

import java.util.*;
import java.util.function.Function;

/**
 * WT001 create form fields ({@code face_wt001_create_form_field}). Besides the field's own relations, the service
 * owns the field-level data of the draft twins of the forms ({@link FaceWT001CreateFormConfig#getDraftTwin()}):
 * the editability of the twin class fields and the preset values of the form fields. Both are kept right on the
 * draft twin ({@code twinFieldEditability}, {@code fieldValuesKit} keyed by twin class field id) — the way a twin
 * carries them in the create flow; the result for the mapping is the field config of every rendered row
 * ({@link FaceWT001CreateFormFieldConfig}: the effective mode and the preset).
 * <p>
 * The head of the created twin is a regular CONFIGURED field row on the system twin class field {@code base_head}
 * ({@code SystemIds.TwinClassField.Base.HEAD_ID}) with the {@code FieldInitializerRootTwin} initializer and the
 * row's {@code field_initializer_root_twin_pointer_id} pointer: the resolved root twin becomes the head of the
 * draft twin (written and read through {@link TwinFieldService#setFieldValue} / {@link TwinFieldService#getFieldValue}
 * — the value lives in the twin's head, not in the field values kit; {@link #loadDraftTwinFields} evaluates the
 * head row of a form first, before the sibling presets and the editability check that read the head); the row's
 * {@code mode} / {@code searchId} / chain create form binding / chain filter form binding are the regular field
 * row config. A head row on a twin class without a head class is a configuration error: logged and hidden from
 * the client ({@link #loadDraftTwinFields}).
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormFieldService extends FaceMultiVariantsService<FaceWT001CreateFormFieldEntity> {
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final TwinClassFieldService twinClassFieldService;
    private final TwinService twinService;
    private final TwinFieldService twinFieldService;
    private final FaceTwinPointerService faceTwinPointerService;
    private final FeaturerService featurerService;
    private final FaceSearchContextService faceSearchContextService;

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

    public void loadTwinClassFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001CreateFormFieldEntity::getTwinClassFieldId,
                FaceWT001CreateFormFieldEntity::getTwinClassField,
                FaceWT001CreateFormFieldEntity::setTwinClassField);
    }

    /**
     * Resolves the field rows of the forms on their draft twins and puts the field configs of every form
     * together ({@link FaceWT001CreateFormConfig#getFields()}: the effective mode and the preset of each row
     * valid for the twin, sorted by order). The field rows of a form arrive with the form (the fields kit is
     * loaded by the form level), the draft twin is the form's own.
     * <p>
     * The order inside the call follows the dependencies on the draft twin's head, as in
     * {@code TwinService.createTwins} (the head, then the permission checks). Within a form the head field
     * row ({@code base_head}) is applied first: its preset becomes the head of the draft twin
     * ({@link TwinFieldService#setFieldValue}), which the sibling presets read ({@code FieldInitializerHead}
     * copies a value from the head). The editability is loaded after all the presets: the draft took the
     * permission schema of its head. The head row is applied like any other row of the call — which is why
     * the method is always given the forms WHOLE, with all the field rows valid for the twin
     * ({@code FaceWT001CreateFormService.getCreateFormConfigs}): the head row is always in the same call as
     * the rows whose presets read it. More than one head row valid for the twin is a configuration error, the
     * last one applied wins.
     */
    public void loadDraftTwinFields(Collection<FaceWT001CreateFormConfig> formConfigs) throws ServiceException {
        Kit<FaceWT001CreateFormConfig, UUID> formConfigsKit = new Kit<>(formConfigs, FaceWT001CreateFormConfig::getConfigEntityId);
        KitGroupedObj<FaceWT001CreateFormFieldEntity, UUID, UUID, FaceWT001CreateFormConfig> neadProccess = new KitGroupedObj<>(
                FaceWT001CreateFormFieldEntity::getId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                field -> formConfigsKit.get(field.getFaceWT001CreateFormId()));
        for (FaceWT001CreateFormConfig formConfig : formConfigs)
            neadProccess.addAll(filterVariantsSorted(formConfig.getConfigEntity().getFields()));

        if (!neadProccess.isEmpty())
            loadTwinClassFields(neadProccess.getList());
        Map<UUID, Map<String, String>> searchParamsByContextId = collectSearchParams(neadProccess.getList());
        for (ImmutablePair<FaceWT001CreateFormConfig, List<FaceWT001CreateFormFieldEntity>> formFields : neadProccess.getGroupedList()) {
            TwinEntity draftTwin = formFields.getLeft().getDraftTwin();
            // the head row leads (the sort is stable): its preset becomes the head of the draft twin, which the sibling presets read
            List<FaceWT001CreateFormFieldEntity> fields = new ArrayList<>(formFields.getRight());
            fields.sort(Comparator.comparingInt(field -> SystemIds.TwinClassField.Base.HEAD_ID.equals(field.getTwinClassFieldId()) ? 0 : 1));
            for (FaceWT001CreateFormFieldEntity field : fields)
                applyDraftTwinPreset(draftTwin, field);
        }
        twinService.loadFieldEditability(formConfigs.stream().map(FaceWT001CreateFormConfig::getDraftTwin).toList()); // last: a head landed by a head row preset switched the draft to the head's permission schema
        for (FaceWT001CreateFormConfig formConfig : formConfigs)
            formConfig.setFields(createFormFieldConfigs(formConfig.getDraftTwin(), neadProccess.getGrouped(formConfig.getConfigEntityId()), searchParamsByContextId));
    }

    /**
     * The params of the dropdown search contexts of the rendered field rows — one collection call for the
     * whole list ({@code FaceSearchContextService.collect}); a row without a context takes the empty params.
     */
    private Map<UUID, Map<String, String>> collectSearchParams(List<FaceWT001CreateFormFieldEntity> fields) throws ServiceException {
        Set<UUID> contextIds = new HashSet<>();
        for (FaceWT001CreateFormFieldEntity field : fields)
            if (field.getSearchContextId() != null)
                contextIds.add(field.getSearchContextId());
        return faceSearchContextService.collect(contextIds);
    }

    /**
     * Field configs of the rows of one form: the effective mode and the preset of each, read on the draft twin
     * of the form — after {@link #loadDraftTwinFields} evaluated the presets and loaded the editability. No row
     * valid for the twin means an empty form.
     */
    private List<FaceWT001CreateFormFieldConfig> createFormFieldConfigs(TwinEntity draftTwin, List<FaceWT001CreateFormFieldEntity> fields, Map<UUID, Map<String, String>> searchParamsByContextId) throws ServiceException {
        List<FaceWT001CreateFormFieldConfig> ret = new ArrayList<>(fields.size());
        for (FaceWT001CreateFormFieldEntity field : fields)
            ret.add(new FaceWT001CreateFormFieldConfig()
                    .setConfigEntity(field)
                    .setMode(getCreateFormFieldMode(draftTwin, field))
                    .setPresetValue(getCreateFormFieldPresetValue(draftTwin, field))
                    .setSearchParams(field.getSearchContextId() == null ? Map.of() : searchParamsByContextId.getOrDefault(field.getSearchContextId(), Map.of())));
        return ret;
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
     * fields as well) — the create-flow check, evaluated on the draft twin of the form (the editability is
     * loaded by {@link #loadDraftTwinFields}).
     */
    private boolean isEditable(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) {
        return Boolean.TRUE.equals(draftTwin.getTwinFieldEditability().get(field.getTwinClassFieldId()));
    }

    /**
     * Mode of the create form field sent to the client: the configured {@link FaceWT001CreateFormFieldMode}, or
     * {@link FaceWT001CreateFormFieldMode#TRANSIENT TRANSIENT} (rendered read-only, not sent) when the current user
     * cannot edit the twin class field ({@link #isEditable}) — the create API rejects any value of such a field, so
     * the client must not send it, whatever is configured (EDITABLE, HIDDEN or IMMUTABLE alike). A base field
     * ({@code twinClassField.isBaseField()}) is sent with its configured mode as is — the editability of a twin
     * carries no entry for base fields (they are not part of the twin class field kit).
     */
    private FaceWT001CreateFormFieldMode getCreateFormFieldMode(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) {
        FaceWT001CreateFormFieldMode mode = field.getMode();
        if (field.getTwinClassField().isBaseField())
            return mode;
        if (mode != null && mode != FaceWT001CreateFormFieldMode.TRANSIENT && !isEditable(draftTwin, field))
            return FaceWT001CreateFormFieldMode.TRANSIENT;
        return mode;
    }

    /**
     * Preset value of the create form field, null when the field has none. Read through the smart
     * {@link TwinFieldService#getFieldValue}: a base field is served by the twin itself — the head row reads
     * the twin's head (set by the head row preset of {@link #loadDraftTwinFields}), a dynamic field reads the draft's field values kit
     * (the initializer presets of {@link #loadDraftTwinFields}). A dynamic field before anything was evaluated
     * on the draft short-circuits to no preset instead: {@code getFieldValue} would deserialize it from the
     * field's own storage slice — a per-storage read against the transient draft that can only come back empty.
     * Serialized to a string by the mapper — the string form of the twin field values.
     */
    private FieldValue getCreateFormFieldPresetValue(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) throws ServiceException {
        if (draftTwin.getFieldValuesKit() == null && !field.getTwinClassField().isBaseField())
            return null; // nothing evaluated on the draft — no storage reads against the transient draft
        FieldValue value = twinFieldService.getFieldValue(draftTwin, field.getTwinClassField());
        return value != null && value.isNotEmpty() ? value : null;
    }
}
