package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.KitUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.service.face.FaceService;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;
import org.twins.face.domain.widget.wt001.FaceWT001Config;
import org.twins.face.dto.rest.widget.wt001.FaceWT001DTOv1;
import org.twins.face.service.widget.FaceWT001FilterFormService;
import org.twins.face.service.widget.FaceWT001FilterService;
import org.twins.face.service.widget.FaceWT001Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;


/**
 * Maps a WT001 table widget resolved for the request — a {@link FaceWT001Config}, assembled per request by
 * {@code FaceWT001Service.getConfig}: the pointed config row with its search params, columns, groupings, filter
 * forms and create forms. The DTO is a rendering DTO — it carries what the client renders, nothing of the config
 * management (the validator rules and the raw form configuration belong to the admin DTOs) — and the config is
 * rendered the same way on every request: no detail mode and no collection modes here. The show modes only decide
 * which related objects are added (the pointed twin, the modal face and — through the nested mappers — the twin
 * class fields and the twin classes). Nothing request-dependent is evaluated here; the only loads are the entity
 * relations the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT001Mapper extends RestSimpleDTOMapper<FaceWT001Config, FaceWT001DTOv1> {
    /**
     * Maps the face part of the widget DTO (always, in its single detail level — see {@link #faceContext}) and the
     * modal face as a related object; the binding is for the modal face.
     */
    @MapperModePointerBinding(modes = FaceMode.ModalFace2FaceMode.class)
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceService faceService;
    @MapperModePointerBinding(modes = TwinMode.FaceWidget2TwinMode.class)
    protected final TwinRestDTOMapperV2 twinRestDTOMapper;
    protected final FaceWT001Service faceWT001Service;
    protected final FaceWT001FilterFormService faceWT001FilterFormService;
    protected final FaceWT001FilterService faceWT001FilterService;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Column2TwinClassFieldMode.class)
    protected final FaceConfigWT001ColumnMapper faceConfigWT001ColumnMapper;

    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Grouping2TwinClassFieldMode.class)
    protected final FaceConfigWT001GroupingMapper faceConfigWT001GroupingMapper;

    protected final FaceConfigWT001FilterFormMapper faceConfigWT001FilterFormMapper;

    protected final FaceConfigWT001CreateFormMapper faceConfigWT001CreateFormMapper;

    @Override
    public void map(FaceWT001Config src, FaceWT001DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT001Entity config = src.getConfig();
        // the face part of the widget DTO in its single detail level
        faceService.loadFace(src);
        faceRestDTOMapper.map(config.getFace(), dst, faceContext(mapperContext));
        dst
                .setKey(config.getKey())
                .setLabel(I18nCacheHolder.addId(config.getLabelI18nId()))
                .setTwinClassId(config.getTwinClassId())
                .setSearchId(config.getSearchId())
                .setDefaultViewMode(config.getDefaultViewMode())
                .setContextId(config.getContextId())
                .setColumns(faceConfigWT001ColumnMapper.convertCollection(src.getColumns(), mapperContext))
                .setGroupings(faceConfigWT001GroupingMapper.convertCollection(src.getGroupings(), mapperContext))
                .setFilterForms(faceConfigWT001FilterFormMapper.convertCollection(src.getFilterForms(), mapperContext))
                .setCreateForms(faceConfigWT001CreateFormMapper.convertCollection(src.getCreateForms(), mapperContext))
                .setPointedTwinId(src.getTargetTwinId());
        // the params are sent only when the context collected something
        Map<String, String> searchParams = src.getSearchParams();
        if (searchParams != null && !searchParams.isEmpty()) {
            dst.setSearchParams(searchParams);
        }
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(src);
            twinRestDTOMapper.postpone(src.getTargetTwin(), mapperContext.forkOnPoint(TwinMode.FaceWidget2TwinMode.SHORT));
        }
        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT001Service.loadModalFaces(config);
            faceRestDTOMapper.postpone(config.getModalFace(), mapperContext.forkOnPoint(FaceMode.ModalFace2FaceMode.SHORT));
            dst.setModalFaceId(config.getModalFaceId());
        }
    }

    /**
     * The face part of the widget DTO in its single detail level: the base face mapper reads {@code FaceMode}, and
     * the mode of the request does not matter for a rendered config.
     */
    private static MapperContext faceContext(MapperContext mapperContext) {
        return mapperContext.fork().setMode(FaceMode.DETAILED);
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceService.loadFace(srcCollection);
        List<FaceWT001Entity> configs = new ArrayList<>(srcCollection.size());
        for (FaceWT001Config src : srcCollection)
            configs.add(src.getConfig());
        // chain filter forms bypass the root-form conversion (they are nested through single convert() recursion):
        // batch their fields and twin class fields over the FULL widget kits
        List<FaceWT001FilterFormEntity> allFilterForms = KitUtils.collectKitItems(configs, FaceWT001Entity::getFilterForms);
        faceWT001FilterFormService.loadFields(allFilterForms);
        List<FaceWT001FilterFormFieldEntity> allFilters = KitUtils.collectKitItems(allFilterForms, FaceWT001FilterFormEntity::getFields);
        faceWT001FilterService.loadTwinClassFields(allFilters);
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(srcCollection);
        }
        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT001Service.loadModalFaces(configs);
        }
    }
}
