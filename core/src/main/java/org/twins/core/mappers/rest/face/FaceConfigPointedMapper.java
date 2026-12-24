package org.twins.core.mappers.rest.face;

import org.springframework.beans.factory.annotation.Autowired;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.dao.face.FaceRootEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;

import java.util.Collection;

/**
 * Base class of the pointed widget mappers — the mappers of the WT* widgets, whose config is a
 * {@link FaceConfigPointed}: a widget variant row (a root config row, so the face part of the DTO comes from
 * {@link FaceConfigRootMapper}) rendered against a target twin. Carries the pointed part of the conversion —
 * the pointed twin id plus the twin as a related object — so a subclass maps only its own widget fields in
 * {@link #mapWidget}. The only show mode here decides whether the pointed twin is added as a related object.
 *
 * The dependencies are field-injected like in FaceConfigRootMapper: Lombok's @RequiredArgsConstructor of a
 * subclass cannot chain a parameterized super constructor.
 */
public abstract class FaceConfigPointedMapper<C extends FaceConfigPointed<E>, D extends FaceWidgetDTOv1, E extends FaceRootEntity & FacePointedEntity> extends FaceConfigRootMapper<C, D, E> {
    @MapperModePointerBinding(modes = TwinMode.FaceWidget2TwinMode.class)
    @Autowired
    protected TwinRestDTOMapperV2 twinRestDTOMapper;

    @Override
    public void map(C src, D dst, MapperContext mapperContext) throws Exception {
        mapFace(src.getConfigEntity(), dst, mapperContext);
        dst.setPointedTwinId(src.getTargetTwinId());
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(src);
            twinRestDTOMapper.postpone(src.getTargetTwin(), mapperContext.forkOnPoint(TwinMode.FaceWidget2TwinMode.SHORT));
        }
        mapWidget(src, dst, mapperContext);
    }

    /**
     * The widget's own fields — everything the widget DTO carries beyond the shared face and pointed part.
     * Called by {@link #map} after that shared part; a collection conversion needs no own face/twin loads: the
     * base batch-loads both in {@link #beforeCollectionConversion}.
     */
    protected abstract void mapWidget(C src, D dst, MapperContext mapperContext) throws Exception;

    @Override
    public void beforeCollectionConversion(Collection<C> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext); // the base batch-loads the faces
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(srcCollection);
        }
    }
}
