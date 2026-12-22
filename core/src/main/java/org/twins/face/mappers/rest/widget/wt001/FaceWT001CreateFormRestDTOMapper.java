package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twin.TwinFieldValueRestDTOMapperV2;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormFieldConfig;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormFieldService;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Maps a WT001 create form resolved for the request — a {@link FaceWT001CreateFormConfig}, the model the form
 * service assembles per request ({@code FaceWT001CreateFormService.getCreateFormConfigs}): the form row, its
 * draft twin and the field configs of the rows valid for the twin (the effective mode and the preset of each).
 * The head of the draft twin is mapped as {@code headTwinId} and postponed by
 * {@code FaceWT001CreateForm2HeadTwinMode}. Nothing request-dependent is evaluated here: the only loads are
 * the entity relations the mapping reads (the twin class of the forms, the twin class fields of the rows
 * and, in MANAGED face mode, their validator rules),
 * on both conversion paths like in every mapper. The form AND its fields are mapped here — there is no field
 * mapper of its own. The chain forms bound to a field arrive already resolved for the twin: the chain create
 * form ({@code chainCreateForm}) is nested into the field DTO by a recursive {@code convert} through THIS
 * mapper, the chain filter form ({@code chainFilterForm} — the filter panel narrowing the dropdown of the
 * field) is converted by the filter form mapper, under the modes of the filter form level.
 */
@Component
@RequiredArgsConstructor
public class FaceWT001CreateFormRestDTOMapper extends RestSimpleDTOMapper<FaceWT001CreateFormConfig, FaceWT001CreateFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final TwinFieldValueRestDTOMapperV2 twinFieldValueRestDTOMapperV2;
    private final FaceWT001FilterFormRestDTOMapper faceWT001FilterFormRestDTOMapper;
    private final FaceWT001CreateFormService faceWT001CreateFormService;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;

    @Override
    public void map(FaceWT001CreateFormConfig src, FaceWT001CreateFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT001CreateFormEntity form = src.getConfig();
        loadRelations(List.of(src), mapperContext);
        TwinEntity headTwin = src.getDraftTwin() != null ? src.getDraftTwin().getHeadTwin() : null;
        dst
                .setId(form.getId())
                .setLabel(I18nCacheHolder.addId(form.getLabelI18nId() != null ? form.getLabelI18nId() : form.getTwinClass().getNameI18NId()))
                .setOrder(form.getOrder())
                .setTwinClassId(form.getTwinClassId())
                .setHeadTwinId(headTwin != null ? headTwin.getId() : null)
                .setFields(mapFields(src.getFields(), mapperContext));

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.HIDE)) {
            twinClassRestDTOMapper.postpone(form.getTwinClass(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.SHORT));
        }
        if (headTwin != null && mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.HIDE)) {
            twinRestDTOMapper.postpone(headTwin, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(form.getFaceWT001Id())
                    .setRoot(form.getRoot())
                    .setTwinPointerValidatorRuleId(form.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                twinPointerValidatorRuleRestDTOMapper.postpone(form.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    /**
     * Maps the field rows of the form and nests the chain forms of each field into its field DTO.
     * {@code chainCreateForm} — the "+ create" affordance bound to the field; resolved for the twin by the form
     * service: null when the field has no chain form bound or the bound form's variant rule is not valid for the
     * twin. Converted through THIS mapper recursively — the chain form's own fields get their chain forms the
     * same way. {@code chainFilterForm} — the filter panel narrowing the dropdown of the field; resolved for the
     * twin the same way (null when unbound or not valid for the twin), converted by the filter form mapper.
     */
    private List<FaceWT001CreateFormFieldDTOv1> mapFields(List<FaceWT001CreateFormFieldConfig> fields, MapperContext mapperContext) throws Exception {
        List<FaceWT001CreateFormFieldDTOv1> fieldDtos = new ArrayList<>(fields.size());
        for (FaceWT001CreateFormFieldConfig fieldConfig : fields) {
            FaceWT001CreateFormFieldDTOv1 fieldDto = mapField(fieldConfig, mapperContext);
            fieldDto.setChainCreateForm(convert(fieldConfig.getChainCreateForm(), mapperContext));
            fieldDto.setChainFilterForm(faceWT001FilterFormRestDTOMapper.convert(fieldConfig.getChainFilterForm(), mapperContext));
            fieldDtos.add(fieldDto);
        }
        return fieldDtos;
    }

    /**
     * Maps one field row of the form from its config: the row itself, the effective {@code mode} and the
     * {@code presetValue} evaluated on the draft twin of the form.
     */
    private FaceWT001CreateFormFieldDTOv1 mapField(FaceWT001CreateFormFieldConfig src, MapperContext mapperContext) throws Exception {
        FaceWT001CreateFormFieldEntity field = src.getConfig();
        TwinClassFieldEntity twinClassField = field.getTwinClassField();
        FaceWT001CreateFormFieldDTOv1 dst = new FaceWT001CreateFormFieldDTOv1()
                .setId(field.getId())
                .setLabel(I18nCacheHolder.addId(field.getLabelI18nId() != null ? field.getLabelI18nId() : twinClassField.getNameI18nId()))
                .setOrder(field.getOrder())
                .setTwinClassFieldId(field.getTwinClassFieldId())
                .setRequired(Boolean.TRUE.equals(twinClassField.getRequired()) || Boolean.TRUE.equals(field.getForceRequired()))
                .setMode(src.getMode())
                .setSearchId(field.getSearchId());
        FieldValue presetValue = src.getPresetValue();
        if (presetValue != null) {
            dst.setPresetValue(twinFieldValueRestDTOMapperV2.convert(presetValue, mapperContext).getValue());
        }

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(twinClassField, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001CreateFormId(field.getFaceWT001CreateFormId())
                    .setChainFaceWT001CreateFormId(field.getChainFaceWT001CreateFormId())
                    .setChainFaceWT001FilterFormId(field.getChainFaceWT001FilterFormId())
                    .setTwinPointerValidatorRuleId(field.getTwinPointerValidatorRuleId())
                    .setFieldInitializerFeaturerId(field.getFieldInitializerFeaturerId())
                    .setFieldInitializerParams(field.getFieldInitializerParams())
                    .setFieldInitializerRootTwinPointerId(field.getFieldInitializerRootTwinPointerId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                twinPointerValidatorRuleRestDTOMapper.postpone(field.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
        return dst;
    }

    /**
     * Loads the entity relations the mapping reads: the twin class of the forms, the twin class fields of their
     * rows and, in MANAGED face mode, the validator rules of both. The first two are already loaded by the
     * assembly of the configs ({@code FaceWT001CreateFormService.getCreateFormConfigs}); the calls stay for the
     * single path, as in every mapper. The collection path loads for all the forms at once.
     */
    private void loadRelations(Collection<FaceWT001CreateFormConfig> srcCollection, MapperContext mapperContext) throws Exception {
        List<FaceWT001CreateFormEntity> forms = new ArrayList<>(srcCollection.size());
        List<FaceWT001CreateFormFieldEntity> fields = new ArrayList<>();
        for (FaceWT001CreateFormConfig src : srcCollection) {
            forms.add(src.getConfig());
            for (FaceWT001CreateFormFieldConfig fieldConfig : src.getFields())
                fields.add(fieldConfig.getConfig());
        }
        faceWT001CreateFormService.loadTwinClasses(forms);
        if (!fields.isEmpty())
            faceWT001CreateFormFieldService.loadTwinClassFields(fields);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
            faceWT001CreateFormService.loadTwinPointerValidatorRules(forms);
            if (!fields.isEmpty())
                faceWT001CreateFormFieldService.loadTwinPointerValidatorRules(fields);
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001CreateFormConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        loadRelations(srcCollection, mapperContext);
    }

}
