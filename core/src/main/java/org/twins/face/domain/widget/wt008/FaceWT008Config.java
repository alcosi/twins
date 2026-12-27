package org.twins.face.domain.widget.wt008;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt008.FaceWT008Entity;

import java.util.Map;


/**
 * A WT008 comments widget resolved for the current request context — the source object of
 * {@code FaceConfigWT008Mapper}, found per request by {@code FaceWT008Service.getConfig}: the pointed
 * config row plus the search params of the comment search (the pointed twin restriction included —
 * the FE re-sends the map as the search params without assembling anything itself).
 */
@Data
@Accessors(chain = true)
public class FaceWT008Config implements FaceConfigRoot<FaceWT008Entity>, FaceConfigPointed<FaceWT008Entity> {
    private TwinEntity targetTwin;
    private FaceWT008Entity configEntity;
    private Map<String, String> twinCommentSearchParams;
}
