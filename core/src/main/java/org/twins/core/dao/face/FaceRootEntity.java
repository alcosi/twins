package org.twins.core.dao.face;

import java.util.UUID;

public interface FaceRootEntity extends FaceVariantEntity {
    UUID getFaceId();
    FaceEntity getFace();
    FaceRootEntity setFace(FaceEntity face);
}
