package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twin.TwinFieldValueRestDTOMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormFieldConfig;
import org.twins.face.dto.rest.widget.wt001.FaceConfigWT001CreateFormDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceConfigWT001CreateFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormFieldService;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Maps a WT001 create form resolved for the request — a {@link FaceWT001CreateFormConfig}, assembled per request by
 * {@code FaceWT001CreateFormService.getCreateFormConfigs} (inside the widget config, or as a chain form of a field):
 * the form row, its draft twin and the field configs of the rows valid for the twin (the effective mode and the
 * preset of each). The DTO is a rendering DTO — it carries what the client renders, nothing of the config management
 * (the validator rules and the raw form configuration belong to the admin DTOs) — and has no detail mode: the show
 * modes only decide whether the twin class and the twin class fields are added as related objects. Nothing
 * request-dependent is evaluated here; the only loads are the entity relations the mapping reads. The form AND its
 * fields are mapped here — there is no field mapper of its own. The chain forms bound to a field arrive already
 * resolved for the twin: the chain create form ({@code chainCreateForm}) is nested into the field DTO by a recursive
 * {@code convert} through THIS mapper, the chain filter form ({@code chainFilterForm} — the filter panel narrowing
 * the dropdown of the field) is converted by the filter form mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT001CreateFormMapper extends RestSimpleDTOMapper<FaceWT001CreateFormConfig, FaceConfigWT001CreateFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    private final TwinFieldValueRestDTOMapperV2 twinFieldValueRestDTOMapperV2;
    private final FaceConfigWT001FilterFormMapper faceConfigWT001FilterFormMapper;
    private final FaceWT001CreateFormService faceWT001CreateFormService;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;

    @Override
    public void map(FaceWT001CreateFormConfig src, FaceConfigWT001CreateFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        loadRelations(List.of(src));
        FaceWT001CreateFormEntity form = src.getConfigEntity();
        dst
                .setId(form.getId())
                .setLabel(I18nCacheHolder.addId(form.getLabelI18nId() != null ? form.getLabelI18nId() : form.getTwinClass().getNameI18NId()))
                .setOrder(form.getOrder())
                .setTwinClassId(form.getTwinClassId())
                .setFaceWT001Id(form.getFaceWT001Id())
                .setFields(mapFields(src.getFields(), mapperContext));

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.HIDE)) {
            twinClassRestDTOMapper.postpone(form.getTwinClass(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.SHORT));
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
    private List<FaceConfigWT001CreateFormFieldDTOv1> mapFields(List<FaceWT001CreateFormFieldConfig> fields, MapperContext mapperContext) throws Exception {
        List<FaceConfigWT001CreateFormFieldDTOv1> fieldDtos = new ArrayList<>(fields.size());
        for (FaceWT001CreateFormFieldConfig fieldConfig : fields) {
            FaceConfigWT001CreateFormFieldDTOv1 fieldDto = mapField(fieldConfig, mapperContext);
            fieldDto.setChainCreateForm(convert(fieldConfig.getChainCreateForm(), mapperContext));
            fieldDto.setChainFilterForm(faceConfigWT001FilterFormMapper.convert(fieldConfig.getChainFilterForm(), mapperContext));
            fieldDtos.add(fieldDto);
        }
        return fieldDtos;
    }

    /**
     * Maps one field row of the form from its config: the row itself, the effective {@code mode} and the
     * {@code presetValue} evaluated on the draft twin of the form.
     */
    private FaceConfigWT001CreateFormFieldDTOv1 mapField(FaceWT001CreateFormFieldConfig src, MapperContext mapperContext) throws Exception {
        FaceWT001CreateFormFieldEntity field = src.getConfigEntity();
        TwinClassFieldEntity twinClassField = field.getTwinClassField();
        FaceConfigWT001CreateFormFieldDTOv1 dst = new FaceConfigWT001CreateFormFieldDTOv1()
                .setId(field.getId())
                .setLabel(I18nCacheHolder.addId(field.getLabelI18nId() != null ? field.getLabelI18nId() : twinClassField.getNameI18nId()))
                .setOrder(field.getOrder())
                .setTwinClassFieldId(field.getTwinClassFieldId())
                .setRequired(Boolean.TRUE.equals(twinClassField.getRequired()) || Boolean.TRUE.equals(field.getForceRequired()))
                .setMode(src.getMode())
                .setSearchId(field.getSearchId())
                .setSearchParams(src.getSearchParams())
                .setFaceWT001CreateFormId(field.getFaceWT001CreateFormId());
        FieldValue presetValue = src.getPresetValue();
        if (presetValue != null) {
            dst.setPresetValue(twinFieldValueRestDTOMapperV2.convert(presetValue, mapperContext).getValue());
        }

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(twinClassField, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateFormField2TwinClassFieldMode.SHORT));
        }
        return dst;
    }

    /**
     * Loads the entity relations the mapping reads: the twin class of the forms and the twin class fields of their
     * rows. They are already loaded by the assembly of the configs ({@code FaceWT001CreateFormService.getCreateFormConfigs});
     * the calls stay for the single path, as in every mapper.
     */
    private void loadRelations(Collection<FaceWT001CreateFormConfig> srcCollection) throws Exception {
        List<FaceWT001CreateFormEntity> forms = new ArrayList<>(srcCollection.size());
        List<FaceWT001CreateFormFieldEntity> fields = new ArrayList<>();
        for (FaceWT001CreateFormConfig src : srcCollection) {
            forms.add(src.getConfigEntity());
            for (FaceWT001CreateFormFieldConfig fieldConfig : src.getFields())
                fields.add(fieldConfig.getConfigEntity());
        }
        faceWT001CreateFormService.loadTwinClasses(forms);
        if (!fields.isEmpty())
            faceWT001CreateFormFieldService.loadTwinClassFields(fields);
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001CreateFormConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        loadRelations(srcCollection);
    }
}
