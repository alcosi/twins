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
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormFieldService;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.Collection;
import java.util.List;

/**
 * Maps a WT001 create form. Works with the form service only: the twin class, the fields kit and the draft
 * twin of the form ({@code FaceWT001CreateFormService.loadDraftTwin}) are loaded in {@link #map} and on the
 * collection path; the head twin is read from the draft. The fields are filtered (validator rules) and sorted
 * through the field service and converted by the field mapper, which loads the rest of the draft twin data itself.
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
        faceWT001CreateFormService.loadChildren(src);
        TwinEntity headTwin = faceWT001CreateFormService.getCreateFormHeadTwin(src);
        // the cascade create forms nest into their parent form (the face_nb001_menu_item children pattern);
        // endless recursion is impossible - parent cycles are rejected by
        // face_wt001_create_form_parent_cycle_guard_trigger (V1.4.406.03)
        List<FaceWT001CreateFormDTOv1> children = src.getChildren() == null ? null
                : convertCollection(faceWT001CreateFormService.filterVariantsSorted(src.getChildren()), mapperContext);
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClass().getNameI18NId()))
                .setOrder(src.getOrder())
                .setTwinClassId(src.getTwinClassId())
                .setHeadTwinId(headTwin != null ? headTwin.getId() : null)
                .setParentFaceWT001CreateFormId(src.getParentFaceWT001CreateFormId())
                .setFields(faceWT001CreateFormFieldRestDTOMapper
                        .convertCollection(faceWT001CreateFormFieldService.filterVariantsSorted(src.getFields()), mapperContext))
                .setChildren(children);

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.HIDE)) {
            twinClassRestDTOMapper.postpone(src.getTwinClass(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2TwinClassMode.SHORT));
        }
        if (headTwin != null && mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.HIDE)) {
            twinRestDTOMapper.postpone(headTwin, mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001CreateForm2HeadTwinMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(src.getFaceWT001Id())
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

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001CreateFormEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001CreateFormService.loadTwinClasses(srcCollection);
        faceWT001CreateFormService.loadFields(srcCollection);
        faceWT001CreateFormService.loadDraftTwin(srcCollection);
        faceWT001CreateFormService.loadChildren(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                faceWT001CreateFormService.loadTwinPointerValidatorRules(srcCollection);
            if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinPointerMode.HIDE))
                faceWT001CreateFormService.loadHeadTwinPointers(srcCollection);
        }
    }
}
