package org.twins.core.mappers.rest.face;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.service.face.FaceService;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;

import java.util.Collection;


/**
 * Maps the pointed part of a face widget — the part every widget DTO shares: the face fields of the widget DTO
 * (always in their single detail level) and the pointed twin as a related object. The pointed config row is a
 * cacheable entity; everything request-dependent around it (variant rules, recursion, counters) is assembled by
 * the owning face service before the mapping. The DTO is a rendering DTO: the validator rule and the target twin
 * pointer of the config row belong to the admin DTOs. The only show mode here decides whether the pointed twin
 * is added as a related object.
 */
@Component
@RequiredArgsConstructor
public class FaceWidgetRestDTOMapper<E extends FacePointedEntity> extends FaceConfigMapper<PointedFace<E>, E, FaceWidgetDTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceService faceService;
    @MapperModePointerBinding(modes = TwinMode.FaceWidget2TwinMode.class)
    protected final TwinRestDTOMapperV2 twinRestDTOMapper;

    @Override
    public void map(PointedFace<E> src, FaceWidgetDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceService.loadFace(src);
        faceRestDTOMapper.map(src.getConfig().getFace(), dst, faceContext(mapperContext));
        dst.setPointedTwinId(src.getTargetTwinId());
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(src);
            twinRestDTOMapper.postpone(src.getTargetTwin(), mapperContext.forkOnPoint(TwinMode.FaceWidget2TwinMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<PointedFace<E>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceService.loadFace(srcCollection);
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(srcCollection);
        }
    }
}
