package org.twins.core.domain.datalist;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (data_list_option_search rows) —
 * for the management API, not to be confused with {@link org.twins.core.domain.search.DataListOptionSearch}
 * (the domain search over data list options).
 */
@Data
@Accessors(chain = true)
public class DataListOptionSearchConfigSearch extends EntitySearch<DataListOptionSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Ternary forceSorting;
    private Set<Integer> sorterFeaturerIdList;
    private Set<Integer> sorterFeaturerIdExcludeList;
}
