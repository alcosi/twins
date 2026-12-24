package org.twins.face.domain.widget.wt004;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt004.FaceWT004Entity;


/**
 * A WT004 images gallery widget resolved for the current request context — the source object of
 * {@code FaceConfigWT004Mapper}, found per request by {@code FaceWT004Service.findPointedFace}: the pointed
 * config row. The widget carries no request data of its own, so the config is the pointed part alone.
 */
@Data
@Accessors(chain = true)
public class FaceWT004Config implements FaceConfigRoot<FaceWT004Entity>, FaceConfigPointed<FaceWT004Entity> {
    private TwinEntity targetTwin;
    private FaceWT004Entity configEntity;
}
