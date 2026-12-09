package org.twins.core.domain.twinclass;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (twin_class_field_search rows) —
 * for the management API, not to be confused with {@link org.twins.core.domain.search.TwinClassFieldSearch}
 * (the domain search over twin class fields).
 */
@Data
@Accessors(chain = true)
public class TwinClassFieldSearchConfigSearch extends EntitySearch<TwinClassFieldSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Ternary forceSorting;
    private Set<Integer> sorterFeaturerIdList;
    private Set<Integer> sorterFeaturerIdExcludeList;
}
