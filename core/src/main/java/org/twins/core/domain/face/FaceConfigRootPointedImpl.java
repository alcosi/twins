package org.twins.core.domain.face;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.dao.face.FaceRootEntity;
import org.twins.core.dao.twin.TwinEntity;

import java.util.UUID;

@Data
@Accessors(chain = true)
public class FaceConfigRootPointedImpl<T extends FaceRootEntity & FacePointedEntity> implements FaceConfigRootPointed<T> {
    private UUID targetTwinId;  // this field can be used to get some twin sift
    private TwinEntity targetTwin;
    private T configEntity;
}
