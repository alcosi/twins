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
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormFieldService;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.Collection;

/**
 * Maps a WT001 create form field. Relies on the WT001 mapper having resolved the create form data of the
 * current request ({@code FaceWT001CreateFormService.resolveCreateFormData}): the entity comes with its twin class field
 * and the preset value is read from the request cache ({@link FaceWT001CreateFormService#getCreateFormFieldPresetValue}).
 */
@Component
@RequiredArgsConstructor
public class FaceWT001CreateFormFieldRestDTOMapper extends RestSimpleDTOMapper<FaceWT001CreateFormFieldEntity, FaceWT001CreateFormFieldDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final TwinFieldValueRestDTOMapperV2 twinFieldValueRestDTOMapperV2;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;
    private final FaceWT001CreateFormService faceWT001CreateFormService;

    @Override
    public void map(FaceWT001CreateFormFieldEntity src, FaceWT001CreateFormFieldDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001CreateFormFieldService.loadTwinClassFields(src);
        faceWT001CreateFormFieldService.loadDraftTwinFields(src);
        TwinClassFieldEntity twinClassField = src.getTwinClassField();
        boolean visible = !Boolean.FALSE.equals(src.getVisible());
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : twinClassField.getNameI18nId()))
                .setOrder(src.getOrder())
                .setTwinClassFieldId(src.getTwinClassFieldId())
                .setRequired(Boolean.TRUE.equals(twinClassField.getRequired()) || Boolean.TRUE.equals(src.getForceRequired()))
                .setVisible(visible)
                .setEditable(visible && !Boolean.FALSE.equals(src.getEditable()));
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
                    .setFieldInitializerParams(src.getFieldInitializerParams());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT001CreateFormFieldService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001CreateFormFieldEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001CreateFormFieldService.loadTwinClassFields(srcCollection);
        faceWT001CreateFormFieldService.loadDraftTwinFields(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT001CreateFormFieldService.loadTwinPointerValidatorRules(srcCollection);
    }
}
