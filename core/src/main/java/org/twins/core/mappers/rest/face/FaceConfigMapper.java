package org.twins.core.mappers.rest.face;

import org.twins.core.dao.face.FaceRootPointedEntity;
import org.twins.core.dao.face.FaceVariantEntity;
import org.twins.core.domain.face.FaceConfig;
import org.twins.core.domain.face.FaceConfigRootPointed;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Base class of the face config mappers — the mappers that convert a face config resolved for the request (a
 * {@link FaceConfig} wrapper assembled by the owning face service) into its rendering DTO. Carries the helpers
 * every such mapper needs: the config rows behind the wrappers (for the batch loads of a collection conversion),
 * the wrappers as base-type pointed configs (the base widget mapper takes the base type), and the context fork
 * that maps the face part of the DTO in its single detail level.
 *
 * The type parameters are ordered {@code <C, D, E>} deliberately: the RestSimpleDTOMapper reflection
 * constructor takes the DTO class from position [1] of the immediate generic superclass — so every layer
 * between a concrete mapper and RestSimpleDTOMapper (this class, FaceConfigRootMapper) must keep the DTO
 * class in the second position.
 */
public abstract class FaceConfigMapper<C extends FaceConfig<E>, D, E extends FaceVariantEntity> extends RestSimpleDTOMapper<C, D> {

    /**
     * The config rows of the wrapped configs — for the batch loads of a collection conversion.
     */
    protected List<E> configs(Collection<C> srcCollection) {
        List<E> configs = new ArrayList<>(srcCollection.size());
        for (C src : srcCollection)
            configs.add(src.getConfigEntity());
        return configs;
    }

    /**
     * The wrapped configs as base-type pointed configs — for the base widget mapper, whose collection methods
     * take the base type (generics are invariant: a {@code Collection<WidgetConfigSubclass>} is not a
     * {@code Collection<FaceConfigRootPointed<…>>}).
     */
    protected static <E extends FaceRootPointedEntity> List<FaceConfigRootPointed<E>> faceConfigRootPointeds(Collection<? extends FaceConfigRootPointed<E>> srcCollection) {
        return new ArrayList<>(srcCollection);
    }


}
