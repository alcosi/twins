package org.twins.face.domain.widget.wt008;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt008.FaceWT008Entity;


/**
 * A WT008 comments widget resolved for the current request context — the source object of
 * {@code FaceConfigWT008Mapper}, found per request by {@code FaceWT008Service.findPointedFace}: the pointed
 * config row. The widget carries no request data of its own, so the config is the pointed part alone.
 */
@Data
@Accessors(chain = true)
public class FaceWT008Config implements FaceConfigRoot<FaceWT008Entity>, FaceConfigPointed<FaceWT008Entity> {
    private TwinEntity targetTwin;
    private FaceWT008Entity configEntity;
}
