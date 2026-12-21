package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twin.TwinFieldValueRestDTOMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormFieldService;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Maps a WT001 create form TOGETHER WITH ITS FIELDS — there is no field mapper of its own. All the field rows
 * of a form valid for the twin go into ONE {@code FaceWT001CreateFormFieldService.loadDraftTwinFields} call,
 * so the head field row ({@code base_head}) is always evaluated together with the rows whose presets read the
 * head ({@code FieldInitializerHead}); a single field row cannot be converted on its own. The twin class, the
 * fields kit and the draft twin of the form ({@code FaceWT001CreateFormService.loadDraftTwin}) and the
 * field-level data of the draft twin (editability, presets) are loaded in {@link #map} and on the collection
 * path — there for the fields of all the forms of the collection at once. Every field variant valid for the
 * twin is sent; {@code mode} is the effective one — the configured mode, or TRANSIENT when the current user
 * cannot edit the twin class field (the create-flow check on the draft twin). The head of the created twin
 * travels inside the fields as the {@code base_head} field row. The chain create form bound to a field
 * ({@code chain_face_wt001_create_form_field_id} — the "+ create" affordance on the field) is nested into the
 * field DTO here: the form service links it onto the field's {@code chainCreateForm} transient when the
 * fields load, so the nesting is a plain recursive {@code convert} through THIS mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceWT001CreateFormRestDTOMapper extends RestSimpleDTOMapper<FaceWT001CreateFormEntity, FaceWT001CreateFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final TwinFieldValueRestDTOMapperV2 twinFieldValueRestDTOMapperV2;
    private final FaceWT001CreateFormService faceWT001CreateFormService;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;

    @Override
    public void map(FaceWT001CreateFormEntity src, FaceWT001CreateFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001CreateFormService.loadTwinClasses(src);
        faceWT001CreateFormService.loadFields(src);
        faceWT001CreateFormService.loadDraftTwin(src);
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClass().getNameI18NId()))
                .setOrder(src.getOrder())
                .setTwinClassId(src.getTwinClassId());
        List<FaceWT001CreateFormFieldEntity> fields = faceWT001CreateFormFieldService.filterVariantsSorted(src.getFields());
        loadFieldData(fields, mapperContext);
        dst.setFields(fields != null ? mapFields(fields, mapperContext) : null);

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.HIDE)) {
            twinClassRestDTOMapper.postpone(src.getTwinClass(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(src.getFaceWT001Id())
                    .setChainFaceWT001CreateFormFieldId(src.getChainFaceWT001CreateFormFieldId())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT001CreateFormService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    /**
     * Maps the field rows of the form for rendering — the variants valid for the twin, sorted by order — and
     * nests the chain create form of each field into its field DTO ({@code chainCreateForm} — the "+ create"
     * affordance bound to the field). The chain form is already STRUCTURALLY linked onto the field's
     * {@code chainCreateForm} transient ({@code FaceWT001CreateFormService.collectChainCreateForms} together
     * with {@code loadFields} — no variant filtering there, the entities are cacheable), so the nesting checks
     * the twin context here ({@code filterVariant}, the chainFilter pattern of the filters) and converts what
     * passes through THIS mapper recursively (the chain form's own fields get their chain forms the same way).
     * Endless recursion is impossible: chain cycles are rejected by
     * {@code face_wt001_create_form_chain_cycle_guard} (migration V1.4.xxx.975.01). A chain form whose variant
     * rule is not valid for the twin is not sent.
     */
    private List<FaceWT001CreateFormFieldDTOv1> mapFields(List<FaceWT001CreateFormFieldEntity> fields, MapperContext mapperContext) throws Exception {
        List<FaceWT001CreateFormFieldDTOv1> fieldDtos = new ArrayList<>(fields.size());
        for (FaceWT001CreateFormFieldEntity field : fields) {
            FaceWT001CreateFormFieldDTOv1 fieldDto = mapField(field, mapperContext);
            // structural link + the twin-context check at mapping time (cache-safe entities)
            FaceWT001CreateFormEntity chainForm = faceWT001CreateFormService.filterVariant(field.getChainCreateForm());
            if (chainForm != null)
                fieldDto.setChainCreateForm(convert(chainForm, mapperContext));
            fieldDtos.add(fieldDto);
        }
        return fieldDtos;
    }

    /**
     * Maps one field row of a form. Called by {@link #mapFields} only — with the field-level data of the
     * draft twin already loaded ({@link #loadFieldData}).
     */
    private FaceWT001CreateFormFieldDTOv1 mapField(FaceWT001CreateFormFieldEntity src, MapperContext mapperContext) throws Exception {
        TwinClassFieldEntity twinClassField = src.getTwinClassField();
        FaceWT001CreateFormFieldDTOv1 dst = new FaceWT001CreateFormFieldDTOv1()
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : twinClassField.getNameI18nId()))
                .setOrder(src.getOrder())
                .setTwinClassFieldId(src.getTwinClassFieldId())
                .setRequired(Boolean.TRUE.equals(twinClassField.getRequired()) || Boolean.TRUE.equals(src.getForceRequired()))
                .setMode(faceWT001CreateFormFieldService.getCreateFormFieldMode(src))
                .setSearchId(src.getSearchId());
        FieldValue presetValue = faceWT001CreateFormFieldService.getCreateFormFieldPresetValue(src);
        if (presetValue != null) {
            dst.setPresetValue(twinFieldValueRestDTOMapperV2.convert(presetValue, mapperContext).getValue());
        }

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(twinClassField, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001CreateFormId(src.getFaceWT001CreateFormId())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId())
                    .setFieldInitializerFeaturerId(src.getFieldInitializerFeaturerId())
                    .setFieldInitializerParams(src.getFieldInitializerParams())
                    .setFieldInitializerRootTwinPointerId(src.getFieldInitializerRootTwinPointerId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
        return dst;
    }

    /**
     * Loads what the field mapping reads: the twin class fields of the rows and the field-level data of the
     * draft twins of their forms — the presets and the editability
     * ({@code FaceWT001CreateFormFieldService.loadDraftTwinFields}; all the rows of a form come together, see
     * the class comment) — plus, in MANAGED face mode, the validator rules of the rows. Idempotent: the
     * collection path loads for all the forms at once, {@link #map} repeats it for a form converted on its
     * own (a chain form).
     */
    private void loadFieldData(Collection<FaceWT001CreateFormFieldEntity> fields, MapperContext mapperContext) throws Exception {
        if (fields == null || fields.isEmpty())
            return;
        faceWT001CreateFormFieldService.loadTwinClassFields(fields);
        faceWT001CreateFormFieldService.loadDraftTwinFields(fields);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT001CreateFormFieldService.loadTwinPointerValidatorRules(fields);
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001CreateFormEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001CreateFormService.loadTwinClasses(srcCollection);
        faceWT001CreateFormService.loadFields(srcCollection);
        faceWT001CreateFormService.loadDraftTwin(srcCollection);
        List<FaceWT001CreateFormFieldEntity> fields = new ArrayList<>();
        for (FaceWT001CreateFormEntity form : srcCollection) {
            List<FaceWT001CreateFormFieldEntity> formFields = faceWT001CreateFormFieldService.filterVariantsSorted(form.getFields());
            if (formFields != null)
                fields.addAll(formFields);
        }
        loadFieldData(fields, mapperContext);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT001CreateFormService.loadTwinPointerValidatorRules(srcCollection);
    }

}
