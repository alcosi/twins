package org.twins.core.domain.datalist;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search predicate rows (data_list_option_search_predicate) —
 * for the management API.
 */
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class DataListOptionSearchPredicateSearch extends EntitySearch<DataListOptionSearchPredicateEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<UUID> searchIdList;
    private Set<UUID> searchIdExcludeList;
    private Set<Integer> finderFeaturerIdList;
    private Set<Integer> finderFeaturerIdExcludeList;
}
