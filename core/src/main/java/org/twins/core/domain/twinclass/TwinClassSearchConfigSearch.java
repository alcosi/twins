package org.twins.core.domain.twinclass;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (twin_class_search rows) —
 * for the management API, not to be confused with {@link org.twins.core.domain.search.TwinClassSearch}
 * (the domain search over twin classes).
 */
@Data
@Accessors(chain = true)
public class TwinClassSearchConfigSearch extends EntitySearch<TwinClassSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Ternary forceSorting;
    private Set<Integer> sorterFeaturerIdList;
    private Set<Integer> sorterFeaturerIdExcludeList;
}
