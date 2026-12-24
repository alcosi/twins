package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.search.EntitySearch;

@Data
@Accessors(chain = true)
public class TwinSearchAliasSearch extends EntitySearch<TwinSearchAliasEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> aliasLikeList;
    private Set<String> aliasNotLikeList;
    private Set<Integer> twinSearchDetectorFeaturerIdList;
    private Set<Integer> twinSearchDetectorFeaturerIdExcludeList;
}
