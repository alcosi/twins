package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.face.FaceWidgetRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001DTOv1;
import org.twins.face.service.widget.FaceWT001ColumnService;
import org.twins.face.service.widget.FaceWT001FilterService;
import org.twins.face.service.widget.FaceWT001GroupingService;
import org.twins.face.service.widget.FaceWT001Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;


@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {FaceMode.class, FaceWT001Modes.FaceWT001CreateFormCollectionMode.class})
public class FaceWT001RestDTOMapper extends RestSimpleDTOMapper<PointedFace<FaceWT001Entity>, FaceWT001DTOv1> {
    protected final FaceWidgetRestDTOMapper<FaceWT001Entity> faceWidgetRestDTOMapper;
    protected final FaceWT001Service faceWT001Service;
    protected final FaceWT001ColumnService faceWT001ColumnService;
    protected final FaceWT001GroupingService faceWT001GroupingService;
    protected final FaceWT001FilterService faceWT001FilterService;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Column2TwinClassFieldMode.class)
    protected final FaceWT001ColumnRestDTOMapper faceWT001ColumnRestDTOMapper;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Grouping2TwinClassFieldMode.class)
    protected final FaceWT001GroupingRestDTOMapper faceWT001GroupingRestDTOMapper;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.class)
    protected final FaceWT001FilterRestDTOMapper faceWT001FilterRestDTOMapper;

    // the collection mode (FaceWT001CreateFormCollectionMode) is the class-level binding above; the nested
    // pointer modes of the form / field mappers are registered by their own field annotations
    protected final FaceWT001CreateFormRestDTOMapper faceWT001CreateFormRestDTOMapper;

    @MapperModePointerBinding(modes = FaceMode.ModalFace2FaceMode.class)
    protected final FaceRestDTOMapper faceRestDTOMapper;

    @Override
    public void map(PointedFace<FaceWT001Entity> src, FaceWT001DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT001Entity config = src.getConfig();
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) { // perhaps we need some separate mode
            case SHORT -> dst
                    .setKey(config.getKey());
            case DETAILED, MANAGED -> {
                faceWT001ColumnService.loadColumns(config);
                faceWT001GroupingService.loadGroupings(config);
                faceWT001FilterService.loadFilters(config);
                dst
                        .setKey(config.getKey())
                        .setLabel(I18nCacheHolder.addId(config.getLabelI18nId()))
                        .setTwinClassId(config.getTwinClassId())
                        .setSearchId(config.getSearchId())
                        .setColumns(faceWT001ColumnRestDTOMapper.convertCollection(faceWT001ColumnService.filterVariantsSorted(config.getColumns()), mapperContext))
                        .setGroupings(faceWT001GroupingRestDTOMapper.convertCollection(faceWT001GroupingService.filterVariantsSorted(config.getGroupings()), mapperContext))
                        .setFilters(faceWT001FilterRestDTOMapper.convertCollection(faceWT001FilterService.filterVariantsSorted(config.getFilters()), mapperContext));
                if (showCreateFormCollection(mapperContext)) {
                    // the single-entity path: no beforeCollectionConversion ran, the forms of this widget are
                    // loaded and resolved inside the create form mapper
                    dst.setCreateForms(faceWT001CreateFormRestDTOMapper.convertCreateForms(config, mapperContext));
                }
                Map<String, String> searchParams = faceWT001Service.getSearchParams(config);
                if (searchParams != null && !searchParams.isEmpty()) {
                    dst.setSearchParams(searchParams);
                }
                if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
                    dst.setContextId(config.getContextId());
                }
            }
        }

        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT001Service.loadModalFaces(config);
            faceRestDTOMapper.postpone(config.getModalFace(), mapperContext.forkOnPoint(FaceMode.ModalFace2FaceMode.SHORT));
            dst.setModalFaceId(config.getModalFaceId());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<PointedFace<FaceWT001Entity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(srcCollection, mapperContext);
        List<FaceWT001Entity> configs = srcCollection.stream().map(PointedFace::getConfig).toList();
        FaceMode faceMode = mapperContext.getModeOrUse(FaceMode.SHORT);
        if (faceMode == FaceMode.DETAILED || faceMode == FaceMode.MANAGED) {
            faceWT001ColumnService.loadColumns(configs);
            faceWT001GroupingService.loadGroupings(configs);
            faceWT001FilterService.loadFilters(configs);
            faceWT001Service.loadSearchParams(configs);
            if (showCreateFormCollection(mapperContext)) {
                faceWT001CreateFormRestDTOMapper.prepareCreateForms(configs);
            }
        }
        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT001Service.loadModalFaces(configs);
        }
    }

    /**
     * Create forms are rendered in DETAILED/MANAGED face mode only, and the client can switch them off with
     * showFaceWT001CreateFormCollectionMode=HIDE: nothing is loaded or resolved then (no draft twins, no
     * initializer evaluation, no edit-permission checks).
     */
    private boolean showCreateFormCollection(MapperContext mapperContext) {
        FaceMode faceMode = mapperContext.getModeOrUse(FaceMode.SHORT);
        return (faceMode == FaceMode.DETAILED || faceMode == FaceMode.MANAGED)
                && mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001CreateFormCollectionMode.HIDE);
    }

}
