package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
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
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001CreateFormDTOv1;
import org.twins.face.service.widget.FaceWT001CreateFormService;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Maps a WT001 create form. The WT001 mapper does not work with the create form service itself: it uses the
 * entry points of this mapper — {@link #prepareCreateForms(Collection)} on its bulk path and
 * {@link #convertCreateForms(FaceWT001Entity, MapperContext)} per widget. They load the forms of the widget(s)
 * and resolve their request data ({@code FaceWT001CreateFormService.resolveCreateFormData}), so a form comes to
 * {@link #map} with its fields kit already filtered (rules, editability) and sorted, and the head twin is read
 * from the request cache ({@link FaceWT001CreateFormService#getCreateFormHeadTwin}).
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

    /**
     * Create forms of one WT001 widget ({@code FaceWT001DTOv1.createForms}): the forms are loaded and resolved
     * here — a no-op when the bulk path ({@link #prepareCreateForms(Collection)}) has already done it — then
     * the valid variants are filtered and converted.
     */
    public List<FaceWT001CreateFormDTOv1> convertCreateForms(FaceWT001Entity widget, MapperContext mapperContext) throws Exception {
        prepareCreateForms(widget);
        return convertCollection(faceWT001CreateFormService.filterVariantsSorted(widget.getCreateForms()), mapperContext);
    }

    /**
     * Bulk path of the WT001 mapper ({@code beforeCollectionConversion}): loads the create forms of every
     * widget and resolves their request data (head twins, draft twins, presets, editability) once for the
     * whole response — e.g. one edit-permission check for the draft twins of all forms.
     */
    public void prepareCreateForms(FaceWT001Entity widget) throws ServiceException {
        prepareCreateForms(Collections.singletonList(widget));
    }

    public void prepareCreateForms(Collection<FaceWT001Entity> widgets) throws ServiceException {
        faceWT001CreateFormService.loadCreateForms(widgets);
        faceWT001CreateFormService.resolveCreateFormData(widgets);
    }

    @Override
    public void map(FaceWT001CreateFormEntity src, FaceWT001CreateFormDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001CreateFormService.loadTwinClasses(src);
        TwinEntity headTwin = faceWT001CreateFormService.getCreateFormHeadTwin(src);
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClass().getNameI18NId()))
                .setOrder(src.getOrder())
                .setTwinClassId(src.getTwinClassId())
                .setHeadTwinId(headTwin != null ? headTwin.getId() : null)
                .setFields(faceWT001CreateFormFieldRestDTOMapper.convertCollection(src.getFields(), mapperContext));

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
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                faceWT001CreateFormService.loadTwinPointerValidatorRules(srcCollection);
            if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateForm2HeadTwinPointerMode.HIDE))
                faceWT001CreateFormService.loadHeadTwinPointers(srcCollection);
        }
    }
}
