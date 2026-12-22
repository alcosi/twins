package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormFieldConfig;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterFormDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001FilterFormService;
import org.twins.face.service.widget.FaceWT001FilterService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Maps a WT001 filter form resolved for the request — a {@link FaceWT001FilterFormConfig}, the model the form
 * service assembles per request ({@code FaceWT001FilterFormService.getFilterFormConfigs}): the form row and
 * the field configs of the rows valid for the twin. Nothing request-dependent is evaluated here: the only
 * loads are the entity relations the mapping reads (the twin class fields of the rows and, in MANAGED face
 * mode, their validator rules), on both conversion paths like in every mapper. The form AND its fields are
 * mapped here — there is no field mapper of its own; the chain filter form bound to a field
 * ({@code chainFilterForm}) arrives already resolved for the twin and is nested into the field DTO by a
 * recursive {@code convert} through THIS mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceWT001FilterFormRestDTOMapper extends RestSimpleDTOMapper<FaceWT001FilterFormConfig, FaceWT001FilterFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final FaceWT001FilterFormService faceWT001FilterFormService;
    private final FaceWT001FilterService faceWT001FilterService;

    @Override
    public void map(FaceWT001FilterFormConfig src, FaceWT001FilterFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT001FilterFormEntity form = src.getConfig();
        loadRelations(List.of(src), mapperContext);
        dst
                .setId(form.getId())
                .setLabel(I18nCacheHolder.addId(form.getLabelI18nId()))
                .setOrder(form.getOrder())
                .setFields(mapFields(src.getFields(), mapperContext));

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
     * Maps the field rows of the form and nests the chain filter form of each field into its field DTO
     * ({@code chainFilterForm} — the panel narrowing the dropdown of a link field; resolved for the twin by
     * the form service: null when the field has no chain form bound or the bound form's variant rule is not
     * valid for the twin). Converted through THIS mapper recursively — the chain form's own fields get their
     * chain forms the same way.
     */
    private List<FaceWT001FilterFormFieldDTOv1> mapFields(List<FaceWT001FilterFormFieldConfig> fields, MapperContext mapperContext) throws Exception {
        List<FaceWT001FilterFormFieldDTOv1> fieldDtos = new ArrayList<>(fields.size());
        for (FaceWT001FilterFormFieldConfig fieldConfig : fields) {
            FaceWT001FilterFormFieldDTOv1 fieldDto = mapField(fieldConfig, mapperContext);
            fieldDto.setChainFilterForm(convert(fieldConfig.getChainFilterForm(), mapperContext));
            fieldDtos.add(fieldDto);
        }
        return fieldDtos;
    }

    /**
     * Maps one field row of the form from its config: the row itself.
     */
    private FaceWT001FilterFormFieldDTOv1 mapField(FaceWT001FilterFormFieldConfig src, MapperContext mapperContext) throws Exception {
        FaceWT001FilterFormFieldEntity field = src.getConfig();
        TwinClassFieldEntity twinClassField = field.getTwinClassField();
        FaceWT001FilterFormFieldDTOv1 dst = new FaceWT001FilterFormFieldDTOv1()
                .setId(field.getId())
                .setLabel(I18nCacheHolder.addId(field.getLabelI18nId() != null ? field.getLabelI18nId() : twinClassField.getNameI18nId()))
                .setOrder(field.getOrder())
                .setSearchId(field.getSearchId())
                .setTwinClassFieldId(field.getTwinClassFieldId());

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(twinClassField, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001FilterFormId(field.getFaceWT001FilterFormId())
                    .setChainFaceWT001FilterFormId(field.getChainFaceWT001FilterFormId())
                    .setTwinPointerValidatorRuleId(field.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                twinPointerValidatorRuleRestDTOMapper.postpone(field.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
        return dst;
    }

    /**
     * Loads the entity relations the mapping reads: the twin class fields of the form's field rows and, in
     * MANAGED face mode, the validator rules of the forms and of the rows. The twin class fields are already
     * loaded by the widget mapper for the whole widget kits on the collection path; the calls stay for the
     * single path, as in every mapper.
     */
    private void loadRelations(Collection<FaceWT001FilterFormConfig> srcCollection, MapperContext mapperContext) throws Exception {
        List<FaceWT001FilterFormEntity> forms = new ArrayList<>(srcCollection.size());
        List<FaceWT001FilterFormFieldEntity> fields = new ArrayList<>();
        for (FaceWT001FilterFormConfig src : srcCollection) {
            forms.add(src.getConfig());
            for (FaceWT001FilterFormFieldConfig fieldConfig : src.getFields())
                fields.add(fieldConfig.getConfig());
        }
        if (!fields.isEmpty())
            faceWT001FilterService.loadTwinClassFields(fields);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
            faceWT001FilterFormService.loadTwinPointerValidatorRules(forms);
            if (!fields.isEmpty())
                faceWT001FilterService.loadTwinPointerValidatorRules(fields);
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001FilterFormConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        loadRelations(srcCollection, mapperContext);
    }

}
