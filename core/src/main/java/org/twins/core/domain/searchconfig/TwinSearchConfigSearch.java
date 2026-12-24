package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.search.EntitySearch;

@Data
@Accessors(chain = true)
public class TwinSearchConfigSearch extends EntitySearch<TwinSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Set<String> descriptionLikeList;
    private Set<String> descriptionNotLikeList;
    private Set<UUID> permissionIdList;
    private Set<UUID> permissionIdExcludeList;
    private Set<UUID> twinSearchAliasIdList;
    private Set<UUID> twinSearchAliasIdExcludeList;
    private Ternary forceSorting;
    private Set<UUID> headTwinSearchIdList;
    private Set<UUID> headTwinSearchIdExcludeList;
    private Set<Integer> twinSearchExecutorFeaturerIdList;
    private Set<Integer> twinSearchExecutorFeaturerIdExcludeList;
}
