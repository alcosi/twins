package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.domain.search.EntitySearch;

@Data
@Accessors(chain = true)
public class TwinClassSearchPredicateSearch extends EntitySearch<TwinClassSearchPredicateEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<UUID> searchIdList;
    private Set<UUID> searchIdExcludeList;
    private Set<Integer> finderFeaturerIdList;
    private Set<Integer> finderFeaturerIdExcludeList;
}
