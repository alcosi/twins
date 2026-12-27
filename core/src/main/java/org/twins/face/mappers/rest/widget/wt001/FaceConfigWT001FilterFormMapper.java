package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormFieldConfig;
import org.twins.face.dto.rest.widget.wt001.FaceConfigWT001FilterFormDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceConfigWT001FilterFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001FilterService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Maps a WT001 filter form resolved for the request — a {@link FaceWT001FilterFormConfig}, assembled per request by
 * {@code FaceWT001FilterFormService.getFilterFormConfigs} (inside the widget config, or as a chain form of a field):
 * the form row and the field configs of the rows valid for the twin. The DTO is a rendering DTO — it carries what
 * the client renders, nothing of the config management (the validator rules and the raw form configuration belong
 * to the admin DTOs) — and has no detail mode: the show mode only decides whether the twin class fields are added
 * as related objects. Nothing request-dependent is evaluated here; the only load is the entity relation the mapping
 * reads. The form AND its fields are mapped here — there is no field mapper of its own; the chain filter form bound
 * to a field ({@code chainFilterForm}) arrives already resolved for the twin and is nested into the field DTO by a
 * recursive {@code convert} through THIS mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT001FilterFormMapper extends RestSimpleDTOMapper<FaceWT001FilterFormConfig, FaceConfigWT001FilterFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    private final FaceWT001FilterService faceWT001FilterService;

    @Override
    public void map(FaceWT001FilterFormConfig src, FaceConfigWT001FilterFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        loadRelations(List.of(src));
        dst
                .setId(src.getConfigEntity().getId())
                .setLabel(I18nCacheHolder.addId(src.getConfigEntity().getLabelI18nId()))
                .setOrder(src.getConfigEntity().getOrder())
                .setFaceWT001Id(src.getConfigEntity().getFaceWT001Id())
                .setFields(mapFields(src.getFields(), mapperContext));
    }

    /**
     * Maps the field rows of the form and nests the chain filter form of each field into its field DTO
     * ({@code chainFilterForm} — the panel narrowing the dropdown of a link field; resolved for the twin by the
     * form service: null when the field has no chain form bound or the bound form's variant rule is not valid for
     * the twin). Converted through THIS mapper recursively — the chain form's own fields get their chain forms the
     * same way.
     */
    private List<FaceConfigWT001FilterFormFieldDTOv1> mapFields(List<FaceWT001FilterFormFieldConfig> fields, MapperContext mapperContext) throws Exception {
        List<FaceConfigWT001FilterFormFieldDTOv1> fieldDtos = new ArrayList<>(fields.size());
        for (FaceWT001FilterFormFieldConfig fieldConfig : fields) {
            FaceConfigWT001FilterFormFieldDTOv1 fieldDto = mapField(fieldConfig, mapperContext);
            fieldDto.setChainFilterForm(convert(fieldConfig.getChainFilterForm(), mapperContext));
            fieldDtos.add(fieldDto);
        }
        return fieldDtos;
    }

    /**
     * Maps one field row of the form from its config: the row itself.
     */
    private FaceConfigWT001FilterFormFieldDTOv1 mapField(FaceWT001FilterFormFieldConfig src, MapperContext mapperContext) throws Exception {
        FaceWT001FilterFormFieldEntity field = src.getConfigEntity();
        TwinClassFieldEntity twinClassField = field.getTwinClassField();
        FaceConfigWT001FilterFormFieldDTOv1 dst = new FaceConfigWT001FilterFormFieldDTOv1()
                .setId(field.getId())
                .setLabel(I18nCacheHolder.addId(field.getLabelI18nId() != null ? field.getLabelI18nId() : twinClassField.getNameI18nId()))
                .setOrder(field.getOrder())
                .setSearchId(field.getSearchId())
                .setSearchParams(src.getSearchParams())
                .setTwinClassFieldId(field.getTwinClassFieldId())
                .setFaceWT001FilterFormId(field.getFaceWT001FilterFormId());

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(twinClassField, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.SHORT));
        }
        return dst;
    }

    /**
     * Loads the entity relation the mapping reads: the twin class fields of the form's field rows. They are
     * already loaded for the whole widget on the collection path of the widget mapper; the call stays for the
     * single path, as in every mapper.
     */
    private void loadRelations(Collection<FaceWT001FilterFormConfig> srcCollection) throws Exception {
        List<FaceWT001FilterFormFieldEntity> fields = new ArrayList<>();
        for (FaceWT001FilterFormConfig src : srcCollection)
            for (FaceWT001FilterFormFieldConfig fieldConfig : src.getFields())
                fields.add(fieldConfig.getConfigEntity());
        if (!fields.isEmpty())
            faceWT001FilterService.loadTwinClassFields(fields);
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001FilterFormConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        loadRelations(srcCollection);
    }
}
