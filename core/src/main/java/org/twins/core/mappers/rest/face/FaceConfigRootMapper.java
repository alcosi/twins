package org.twins.core.mappers.rest.face;

import org.springframework.beans.factory.annotation.Autowired;
import org.twins.core.dao.face.FaceRootEntity;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.service.face.FaceService;

import java.util.Collection;

/**
 * Base class of the face config mappers whose config row owns the rendered face itself — a
 * {@link FaceRootEntity}: a page, a navbar, a standalone widget config. As opposed to the child config levels
 * (menu items, tabs, buttons), which have no face of their own, and the pointed widgets, which add their
 * pointed part on top (FaceConfigPointedMapper). Carries the face part of the conversion: {@link #map}
 * loads the config's face row and maps it into the face fields of the DTO (in their single detail level)
 * and then calls {@link #mapRoot} for the config's own fields; a collection conversion needs no face load
 * of its own — the faces are batch-loaded before the per-item mapping.
 *
 * The dependencies are field-injected like in FaceVariantsService: Lombok's @RequiredArgsConstructor of a
 * subclass cannot chain a parameterized super constructor, so constructor injection here would force manual
 * constructors everywhere.
 */
public abstract class FaceConfigRootMapper<C extends FaceConfigVariant<E>, D extends FaceDTOv1, E extends FaceRootEntity> extends FaceConfigMapper<C, D, E> {
    @Autowired
    protected FaceRestDTOMapper faceRestDTOMapper;
    @Autowired
    protected FaceService faceService;

    @Override
    public void map(C src, D dst, MapperContext mapperContext) throws Exception {
        mapFace(src.getConfigEntity(), dst, mapperContext);
        mapRoot(src, dst, mapperContext);
    }

    /**
     * The root config's own fields — everything the DTO carries beyond the shared face part. Called by
     * {@link #map} after that part. The pointed widget family overrides this hook with its pointed part and
     * its own {@code mapWidget} hook on top.
     */
    protected abstract void mapRoot(C src, D dst, MapperContext mapperContext) throws Exception;

    /**
     * Loads the face row of the config and maps the face part of the DTO — the fields every face DTO shares,
     * always in their single detail level (see {@link #faceContext}). The load is idempotent: in a collection
     * conversion the faces are already batch-loaded by {@link #beforeCollectionConversion}.
     */
    protected void mapFace(E config, D dst, MapperContext mapperContext) throws Exception {
        faceService.loadFace(config);
        faceRestDTOMapper.map(config.getFace(), dst, faceContext(mapperContext));
    }

    /**
     * Batch-loads the faces of the whole collection before the per-item mapping. A single conversion maps
     * through {@link #mapFace} without this step and takes the single-item load there.
     */
    @Override
    public void beforeCollectionConversion(Collection<C> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceService.loadFace(configs(srcCollection));
    }

    /**
     * The face part of the DTO in its single detail level: the base face mapper reads {@code FaceMode}, and the
     * mode of the request does not matter for a rendered config. The fork shares the related objects with the
     * original context, so everything postponed inside lands in the same response.
     */
    protected static MapperContext faceContext(MapperContext mapperContext) {
        return mapperContext.fork().setMode(FaceMode.DETAILED);
    }
}
