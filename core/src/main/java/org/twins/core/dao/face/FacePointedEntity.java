package org.twins.core.dao.face;

import org.twins.core.dao.twin.TwinPointerEntity;

import java.util.UUID;

public interface FacePointedEntity extends FaceVariantEntity {
    UUID getTargetTwinPointerId();
    UUID getFaceId();
    FaceEntity getFace();
    TwinPointerEntity getTargetTwinPointer();
    /**
     * Covariant signature: entities use {@code @Accessors(chain = true)}, so the Lombok-generated
     * setter returns the concrete entity type — a valid override of this method.
     */
    FacePointedEntity setFace(FaceEntity face);
    /**
     * Covariant signature, see {@link #setFace}.
     */
    FacePointedEntity setTargetTwinPointer(TwinPointerEntity targetTwinPointer);
}
