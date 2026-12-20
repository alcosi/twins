package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormFieldDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormFieldService;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.*;

/**
 * Maps a WT001 create form. Works with the form service only: the twin class, the fields kit and the draft
 * twin of the form ({@code FaceWT001CreateFormService.loadDraftTwin}) are loaded in {@link #map} and on the
 * collection path; the head twin is read from the draft. The fields are filtered (validator rules) and sorted
 * through the field service and converted by the field mapper, which loads the rest of the draft twin data.
 * The chain create form bound to a field ({@code chain_face_wt001_create_form_field_id} — the "+ create"
 * affordance on the field) is nested into the field DTO here: the form service links it onto the field's
 * {@code chainCreateForm} transient when the fields load, so the nesting is a plain recursive {@code convert}
 * through THIS mapper — no cross-mapper injection (the field mapper stays independent of the form one).
 */
@Component
@RequiredArgsConstructor
public class FaceWT001CreateFormRestDTOMapper extends RestSimpleDTOMapper<FaceWT001CreateFormEntity, FaceWT001CreateFormDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001CreateForm2HeadTwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final FaceWT001CreateFormFieldRestDTOMapper faceWT001CreateFormFieldRestDTOMapper;
    private final FaceWT001CreateFormService faceWT001CreateFormService;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;

    @Override
    public void map(FaceWT001CreateFormEntity src, FaceWT001CreateFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001CreateFormService.loadTwinClasses(src);
        faceWT001CreateFormService.loadFields(src);
        faceWT001CreateFormService.loadDraftTwin(src);
        TwinEntity headTwin = faceWT001CreateFormService.getCreateFormHeadTwin(src);
        List<FaceWT001CreateFormFieldEntity> fields = faceWT001CreateFormFieldService.filterVariantsSorted(src.getFields());
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClass().getNameI18NId()))
                .setOrder(src.getOrder())
                .setTwinClassId(src.getTwinClassId())
                .setHeadTwinId(headTwin != null ? headTwin.getId() : null)
                .setFields(faceWT001CreateFormFieldRestDTOMapper.convertCollection(fields, mapperContext));
        nestChainCreateForms(fields, dst.getFields(), mapperContext);

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.HIDE)) {
            twinClassRestDTOMapper.postpone(src.getTwinClass(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.SHORT));
        }
        if (headTwin != null && mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.HIDE)) {
            twinRestDTOMapper.postpone(headTwin, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(src.getFaceWT001Id())
                    .setChainFaceWT001CreateFormFieldId(src.getChainFaceWT001CreateFormFieldId())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId())
                    .setHeadTwinPointerId(src.getHeadTwinPointerId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT001CreateFormService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
            if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinPointerMode.HIDE)) {
                faceWT001CreateFormService.loadHeadTwinPointers(src);
                twinPointerRestDTOMapper.postpone(src.getHeadTwinPointer(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2HeadTwinPointerMode.SHORT));
            }
        }
    }

    /**
     * Nests the chain create form of each field into its field DTO ({@code chainCreateForm}) — the "+ create"
     * affordance bound to the field. The chain form is already STRUCTURALLY linked onto the field's
     * {@code chainCreateForm} transient ({@code FaceWT001CreateFormService.collectChainCreateForms} together
     * with {@code loadFields} — no variant filtering there, the entities are cacheable), so the nesting checks
     * the twin context here ({@code filterVariant}, the chainFilter pattern of the filters) and converts what
     * passes through THIS mapper recursively (the chain form's own fields get their chain forms the same way).
     * Endless recursion is impossible: chain cycles are rejected by
     * {@code face_wt001_create_form_chain_cycle_guard} (migration V1.4.xxx.975.03). A chain form whose variant
     * rule is not valid for the twin is not sent.
     */
    private void nestChainCreateForms(List<FaceWT001CreateFormFieldEntity> fields, List<FaceWT001CreateFormFieldDTOv1> fieldDtos, MapperContext mapperContext) throws Exception {
        if (fields == null || fieldDtos == null)
            return;
        Map<UUID, FaceWT001CreateFormFieldDTOv1> fieldDtoById = new HashMap<>();
        for (FaceWT001CreateFormFieldDTOv1 fieldDto : fieldDtos)
            fieldDtoById.put(fieldDto.getId(), fieldDto);
        for (FaceWT001CreateFormFieldEntity field : fields) {
            // structural link + the twin-context check at mapping time (cache-safe entities)
            FaceWT001CreateFormEntity chainForm = faceWT001CreateFormService.filterVariant(field.getChainCreateForm());
            if (chainForm == null)
                continue;
            FaceWT001CreateFormFieldDTOv1 fieldDto = fieldDtoById.get(field.getId());
            if (fieldDto != null)
                fieldDto.setChainCreateForm(convert(chainForm, mapperContext));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001CreateFormEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001CreateFormService.loadTwinClasses(srcCollection);
        faceWT001CreateFormService.loadFields(srcCollection);
        faceWT001CreateFormService.loadDraftTwin(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                faceWT001CreateFormService.loadTwinPointerValidatorRules(srcCollection);
            if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinPointerMode.HIDE))
                faceWT001CreateFormService.loadHeadTwinPointers(srcCollection);
        }
    }

}
