package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.search.EntitySearch;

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
