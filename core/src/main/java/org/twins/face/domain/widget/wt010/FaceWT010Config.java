package org.twins.face.domain.widget.wt010;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt010.FaceWT010Entity;

import java.util.Map;


/**
 * A WT010 widget resolved for the current request context — the source object of
 * {@code FaceConfigWT010Mapper}, found per request by {@code FaceWT010Service.getConfig}: the pointed
 * config row plus the search params of the twin class search — empty today (the predicates of the class
 * search need no context); the FE re-sends the map as the search params without assembling anything itself.
 */
@Data
@Accessors(chain = true)
public class FaceWT010Config implements FaceConfigRoot<FaceWT010Entity>, FaceConfigPointed<FaceWT010Entity> {
    private TwinEntity targetTwin;
    private FaceWT010Entity configEntity;
    private Map<String, String> twinClassSearchParams;
}
