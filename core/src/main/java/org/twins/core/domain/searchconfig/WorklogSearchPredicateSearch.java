package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.search.EntitySearch;

@Data
@Accessors(chain = true)
public class WorklogSearchPredicateSearch extends EntitySearch<WorklogSearchPredicateEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<UUID> searchIdList;
    private Set<UUID> searchIdExcludeList;
    private Set<Integer> finderFeaturerIdList;
    private Set<Integer> finderFeaturerIdExcludeList;
}
