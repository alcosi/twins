package org.twins.core.domain.searchconfig;

import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.search.EntitySearch;

@Data
@Accessors(chain = true)
public class TwinSearchSortSearch extends EntitySearch<TwinSearchSortEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<UUID> searchIdList;
    private Set<UUID> searchIdExcludeList;
    private Set<UUID> twinClassFieldIdList;
    private Set<UUID> twinClassFieldIdExcludeList;
}
