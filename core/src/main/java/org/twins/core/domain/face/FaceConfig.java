package org.twins.core.domain.face;

import org.twins.core.dao.face.FaceConfigEntity;

import java.util.UUID;

/**
 * A face config row together with the data resolved for the current request context — the source object of
 * the mappers of the context-dependent face levels (a pointed widget config: {@link FaceConfigRootPointed}; a WT001
 * create form with the presets and the effective modes of its fields). The config row is a cacheable entity
 * and carries no request-dependent data: everything that depends on the twin, the user or the variant rules
 * of the request lives on the wrapper, assembled by the owning service per request, before the mapping.
 */
public interface FaceConfig<T extends FaceConfigEntity> {
    T getConfigEntity();
    void setConfigEntity(T configEntity);
    default UUID getConfigEntityId() {
        return getConfigEntity().getId();
    }
}
