package org.twins.core.domain.twin;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.date.DataTimeRange;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (twin_search rows) — for the management API,
 * not to be confused with {@link org.twins.core.domain.search.TwinSearch} (the domain search
 * over twins).
 */
@Data
@Accessors(chain = true)
public class TwinSearchConfigSearch extends EntitySearch<TwinSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Set<String> descriptionLikeList;
    private Set<String> descriptionNotLikeList;
    private Ternary forceSorting;
    private Set<UUID> permissionIdList;
    private Set<UUID> permissionIdExcludeList;
    private Set<UUID> twinSearchAliasIdList;
    private Set<UUID> twinSearchAliasIdExcludeList;
    private Set<UUID> headTwinSearchIdList;
    private Set<UUID> headTwinSearchIdExcludeList;
    private Set<Integer> executorFeaturerIdList;
    private Set<Integer> executorFeaturerIdExcludeList;
    private DataTimeRange createdAt;
}
