package org.twins.core.dao.face;

import org.twins.core.dao.twin.TwinPointerEntity;

import java.util.UUID;

public interface FacePointedEntity extends FaceConfigEntity {
    UUID getTargetTwinPointerId();
    TwinPointerEntity getTargetTwinPointer();
    FacePointedEntity setTargetTwinPointer(TwinPointerEntity targetTwinPointer);
}
