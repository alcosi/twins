package org.twins.face.domain.widget.wt012;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt012.FaceWT012Entity;

import java.util.Map;


/**
 * A WT012 worklog widget resolved for the current request context — the source object of
 * {@code FaceConfigWT012Mapper}, found per request by {@code FaceWT012Service.getConfig}: the pointed
 * config row plus the search params of both configured searches — the worklog search context carries
 * the pointed twin restriction, the user options search context is assembled alongside it. The FE
 * re-sends both maps as the search params without assembling anything itself.
 */
@Data
@Accessors(chain = true)
public class FaceWT012Config implements FaceConfigRoot<FaceWT012Entity>, FaceConfigPointed<FaceWT012Entity> {
    private TwinEntity targetTwin;
    private FaceWT012Entity configEntity;
    private Map<String, String> worklogSearchParams;
    private Map<String, String> alienUserSearchParams;
}
