package org.twins.core.service.face;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.springframework.stereotype.Service;
import org.twins.core.dao.face.FaceMultiVariantEntity;

import java.util.*;

/**
 * Variant service for ordered multi-variant configs (menu items, tabs, columns, buttons, ...):
 * unlike single-variant configs resolved via {@link #findSingleVariant(UUID)}, the whole
 * collection of suitable variants is rendered, ordered by the {@code order} column. Sorting lives
 * here so neither repositories nor mappers re-implement it.
 */
@Service
public abstract class FaceMultiVariantsService<T extends FaceMultiVariantEntity> extends FaceVariantsService<T> {

    /**
     * Sorts by order ascending, nulls last. Override to add tie-breakers (menu items also
     * fall back to the business key when orders collide).
     */
    public List<T> sort(Collection<T> variants) {
        List<T> list = new ArrayList<>(variants);
        list.sort(Comparator.comparing(FaceMultiVariantEntity::getOrder, Comparator.nullsLast(Integer::compareTo)));
        return list;
    }

    public List<T> filterVariantsSorted(Kit<T, UUID> variants) throws ServiceException {
        if (variants == null)
            return null;
        return filterVariantsSorted(variants.getCollection());
    }

    public List<T> filterVariantsSorted(Collection<T> variants) throws ServiceException {
        if (variants == null)
            return null;
        return sort(filterVariants(variants));
    }
}
