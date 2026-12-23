package org.twins.core.mappers.rest.face;

import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.dao.face.FaceVariantEntity;
import org.twins.core.domain.face.FaceConfig;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Base class of the face config mappers — the mappers that convert a face config resolved for the request (a
 * {@link FaceConfig} wrapper assembled by the owning face service) into its rendering DTO. Carries the helpers
 * every such mapper needs: the config rows behind the wrappers (for the batch loads of a collection conversion),
 * the wrappers as pointed faces (the base widget mapper takes the base type), and the context fork that maps the
 * face part of the DTO in its single detail level.
 */
public abstract class FaceConfigMapper<C extends FaceConfig<E>, E extends FaceVariantEntity, D> extends RestSimpleDTOMapper<C, D> {

    /**
     * The config rows of the wrapped configs — for the batch loads of a collection conversion.
     */
    protected List<E> configs(Collection<C> srcCollection) {
        List<E> configs = new ArrayList<>(srcCollection.size());
        for (C src : srcCollection)
            configs.add(src.getConfig());
        return configs;
    }

    /**
     * The wrapped configs as pointed faces — for the base widget mapper, whose collection methods take the base
     * type (generics are invariant: a {@code Collection<PointedFaceSubclass>} is not a
     * {@code Collection<PointedFace<…>>}).
     */
    protected static <E extends FacePointedEntity> List<PointedFace<E>> pointedFaces(Collection<? extends PointedFace<E>> srcCollection) {
        return new ArrayList<>(srcCollection);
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
