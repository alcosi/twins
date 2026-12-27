package org.twins.core.featurer.space.sorter;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchSorter;

@FeaturerType(id = FeaturerTwins.TYPE_68,
        name = "SpaceRoleUserSorter",
        description = "Order space role user search")
public abstract class SpaceRoleUserSorter extends SearchSorter<SpaceRoleUserEntity> {
}
