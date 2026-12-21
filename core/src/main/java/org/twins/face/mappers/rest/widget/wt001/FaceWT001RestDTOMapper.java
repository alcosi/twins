package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.KitUtils;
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
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001DTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterFormFieldDTOv1;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterFormDTOv1;
import org.twins.face.service.widget.*;

import java.util.ArrayList;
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
    protected final FaceWT001FilterFormService faceWT001FilterFormService;
    protected final FaceWT001CreateFormService faceWT001CreateFormService;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Column2TwinClassFieldMode.class)
    protected final FaceWT001ColumnRestDTOMapper faceWT001ColumnRestDTOMapper;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Grouping2TwinClassFieldMode.class)
    protected final FaceWT001GroupingRestDTOMapper faceWT001GroupingRestDTOMapper;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.class)
    protected final FaceWT001FilterFormFieldRestDTOMapper faceWT001FilterFormFieldRestDTOMapper;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001FilterForm2TwinClassMode.class)
    protected final FaceWT001FilterFormRestDTOMapper faceWT001FilterFormRestDTOMapper;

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
                faceWT001FilterFormService.loadFilterForms(config);
                dst
                        .setKey(config.getKey())
                        .setLabel(I18nCacheHolder.addId(config.getLabelI18nId()))
                        .setTwinClassId(config.getTwinClassId())
                        .setSearchId(config.getSearchId())
                        .setDefaultViewMode(config.getDefaultViewMode())
                        .setColumns(faceWT001ColumnRestDTOMapper.convertCollection(
                                faceWT001ColumnService.filterVariantsSorted(config.getColumns()), mapperContext))
                        .setGroupings(faceWT001GroupingRestDTOMapper.convertCollection(
                                faceWT001GroupingService.filterVariantsSorted(config.getGroupings()), mapperContext))
                        .setFilters(rootFilterFields(config, mapperContext));
                if (showCreateFormCollection(mapperContext)) {
                    faceWT001CreateFormService.loadCreateForms(config);
                    // only the chain roots: the chain forms arrive nested into the field DTOs they are bound to
                    dst.setCreateForms(faceWT001CreateFormRestDTOMapper.convertCollection(
                            faceWT001CreateFormService.filterVariantsSorted(config.getRootCreateForms()), mapperContext));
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
            faceWT001FilterFormService.loadFilterForms(configs);
            // chain forms bypass the root-form conversion (they are nested through single convert()
            // recursion): batch their fields and twin class fields over the FULL widget kits
            List<FaceWT001FilterFormEntity> allFilterForms = KitUtils.collectKitItems(configs, FaceWT001Entity::getFilterForms);
            faceWT001FilterFormService.loadFields(allFilterForms);
            List<FaceWT001FilterFormFieldEntity> allFilters = KitUtils.collectKitItems(allFilterForms, FaceWT001FilterFormEntity::getFields);
            faceWT001FilterService.loadTwinClassFields(allFilters);
            faceWT001Service.loadSearchParams(configs);
            if (showCreateFormCollection(mapperContext)) {
                faceWT001CreateFormService.loadCreateForms(configs);
            }
        }
        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT001Service.loadModalFaces(configs);
        }
    }

    /**
     * Fields of the valid top-level filter forms, flattened so {@code filters[]} stays the panel the
     * client already renders. Chain forms ride {@code chainFilterForm} of the field they are bound to.
     */
    private List<FaceWT001FilterFormFieldDTOv1> rootFilterFields(FaceWT001Entity config, MapperContext mapperContext) throws Exception {
        List<FaceWT001FilterFormFieldDTOv1> filters = new ArrayList<>();
        List<FaceWT001FilterFormEntity> rootForms = faceWT001FilterFormService.filterVariantsSorted(config.getRootFilterForms());
        if (rootForms == null)
            return filters;
        for (FaceWT001FilterFormEntity form : rootForms) {
            FaceWT001FilterFormDTOv1 formDto = faceWT001FilterFormRestDTOMapper.convert(form, mapperContext);
            if (formDto != null && formDto.getFields() != null)
                filters.addAll(formDto.getFields());
        }
        return filters;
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
