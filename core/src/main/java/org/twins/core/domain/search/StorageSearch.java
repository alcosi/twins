package org.twins.core.domain.search;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.date.DataTimeRange;
import org.twins.core.dao.resource.StorageEntity;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
public class StorageSearch extends EntitySearch<StorageEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> descriptionLikeList;
    private Set<String> descriptionNotLikeList;
    private Set<Integer> storagerFeaturerIdList;
    private Set<Integer> storagerFeaturerIdExcludeList;
    private DataTimeRange createdAt;
    private DataTimeRange updatedAt;
}
