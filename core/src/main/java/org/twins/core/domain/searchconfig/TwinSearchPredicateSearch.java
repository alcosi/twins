package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.domain.search.EntitySearch;

@Data
@Accessors(chain = true)
public class TwinSearchPredicateSearch extends EntitySearch<TwinSearchPredicateEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<UUID> searchIdList;
    private Set<UUID> searchIdExcludeList;
    private Set<String> descriptionLikeList;
    private Set<String> descriptionNotLikeList;
    private Set<Integer> finderFeaturerIdList;
    private Set<Integer> finderFeaturerIdExcludeList;
}
