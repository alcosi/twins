package org.twins.core.domain.twinstatus;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (twin_status_search rows) —
 * for the management API, not to be confused with {@link org.twins.core.domain.search.TwinStatusSearch}
 * (the domain search over twin statuses).
 */
@Data
@Accessors(chain = true)
public class TwinStatusSearchConfigSearch extends EntitySearch<TwinStatusSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Ternary forceSorting;
    private Set<Integer> sorterFeaturerIdList;
    private Set<Integer> sorterFeaturerIdExcludeList;
}
