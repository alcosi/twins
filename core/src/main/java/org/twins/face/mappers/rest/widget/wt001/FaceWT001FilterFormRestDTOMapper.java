package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterFormFieldDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterFormDTOv1;
import org.twins.face.service.widget.FaceWT001FilterFormService;
import org.twins.face.service.widget.FaceWT001FilterService;

import java.util.*;

/**
 * Maps a WT001 filter form. The chain filter form bound to a field is nested into the field DTO
 * here: the form service links it onto the field's {@code chainFilterForm} transient when the
 * fields load, so the nesting is a recursive convert through THIS mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceWT001FilterFormRestDTOMapper extends RestSimpleDTOMapper<FaceWT001FilterFormEntity, FaceWT001FilterFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001FilterForm2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final FaceWT001FilterFormFieldRestDTOMapper faceWT001FilterFormFieldRestDTOMapper;
    private final FaceWT001FilterFormService faceWT001FilterFormService;
    private final FaceWT001FilterService faceWT001FilterService;

    @Override
    public void map(FaceWT001FilterFormEntity src, FaceWT001FilterFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001FilterFormService.loadTwinClasses(src);
        faceWT001FilterFormService.loadFields(src);
        List<FaceWT001FilterFormFieldEntity> fields = faceWT001FilterService.filterVariantsSorted(src.getFields());
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClass().getNameI18NId()))
                .setOrder(src.getOrder())
                .setTwinClassId(src.getTwinClassId())
                .setFields(faceWT001FilterFormFieldRestDTOMapper.convertCollection(fields, mapperContext));
        nestChainFilterForms(fields, dst.getFields(), mapperContext);

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001FilterForm2TwinClassMode.HIDE)) {
            twinClassRestDTOMapper.postpone(src.getTwinClass(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001FilterForm2TwinClassMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(src.getFaceWT001Id())
                    .setChainFaceWT001FilterFormFieldId(src.getChainFaceWT001FilterFormFieldId())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT001FilterFormService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    /**
     * Nests the chain filter form of each field into its field DTO. The chain form is structurally
     * linked onto the field; the twin-context check happens here. A chain form whose variant rule
     * is not valid is not sent. Recursion terminates: chain cycles are rejected by the DB trigger.
     */
    private void nestChainFilterForms(List<FaceWT001FilterFormFieldEntity> fields, List<FaceWT001FilterFormFieldDTOv1> fieldDtos, MapperContext mapperContext) throws Exception {
        if (fields == null || fieldDtos == null)
            return;
        Map<UUID, FaceWT001FilterFormFieldDTOv1> fieldDtoById = new HashMap<>();
        for (FaceWT001FilterFormFieldDTOv1 fieldDto : fieldDtos)
            fieldDtoById.put(fieldDto.getId(), fieldDto);
        for (FaceWT001FilterFormFieldEntity field : fields) {
            FaceWT001FilterFormEntity chainForm = faceWT001FilterFormService.filterVariant(field.getChainFilterForm());
            if (chainForm == null)
                continue;
            FaceWT001FilterFormFieldDTOv1 fieldDto = fieldDtoById.get(field.getId());
            if (fieldDto != null)
                fieldDto.setChainFilterForm(convert(chainForm, mapperContext));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001FilterFormEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001FilterFormService.loadTwinClasses(srcCollection);
        faceWT001FilterFormService.loadFields(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT001FilterFormService.loadTwinPointerValidatorRules(srcCollection);
    }
}
