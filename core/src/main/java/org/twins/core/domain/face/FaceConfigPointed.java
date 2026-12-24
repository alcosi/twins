package org.twins.core.domain.face;

import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.dao.twin.TwinEntity;

import java.util.UUID;

/**
 * A pointed widget config — the config of a widget that renders against a target twin: the twin is resolved
 * once per request and carried here; the twin id is derived from it (there is no separate id field).
 */
public interface FaceConfigPointed<T extends FacePointedEntity> extends FaceConfigVariant<T> {
    default UUID getTargetTwinId() {
        return getTargetTwin().getId();
    }

    TwinEntity getTargetTwin();

    /**
     * Covariant signature: implementations use {@code @Accessors(chain = true)}, so the Lombok-generated
     * setter returns the concrete config type — a valid override of this method.
     */
    FaceConfigPointed<T> setTargetTwin(TwinEntity twinEntity);
}
