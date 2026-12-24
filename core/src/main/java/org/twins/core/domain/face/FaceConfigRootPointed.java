package org.twins.core.domain.face;

import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.dao.face.FaceRootEntity;
import org.twins.core.dao.twin.TwinEntity;

import java.util.UUID;

public interface FaceConfigRootPointed<T extends FaceRootEntity & FacePointedEntity> extends FaceConfig<T> {
    UUID getTargetTwinId();
    TwinEntity getTargetTwin();
    void setTargetTwin(TwinEntity twinEntity);
    void setTargetTwinId(UUID twinId);
}
