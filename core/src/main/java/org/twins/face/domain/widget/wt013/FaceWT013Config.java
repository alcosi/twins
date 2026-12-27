package org.twins.face.domain.widget.wt013;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt013.FaceWT013Entity;

import java.util.Map;

/**
 * A WT013 space members widget resolved for the current request context — the source object of
 * {@code FaceConfigWT013Mapper}, found per request by {@code FaceWT013Service.getConfig}: the pointed
 * config row plus the search params of its three configured searches — the members search and the role
 * options search carry the pointed twin restriction, the user options search is assembled alongside
 * them. The FE re-sends all maps as the search params without assembling anything itself.
 */
@Data
@Accessors(chain = true)
public class FaceWT013Config implements FaceConfigRoot<FaceWT013Entity>, FaceConfigPointed<FaceWT013Entity> {
    private TwinEntity targetTwin;
    private FaceWT013Entity configEntity;
    private Map<String, String> spaceRoleUserSearchParams;
    private Map<String, String> spaceRoleSearchParams;
    private Map<String, String> userSearchParams;
}
