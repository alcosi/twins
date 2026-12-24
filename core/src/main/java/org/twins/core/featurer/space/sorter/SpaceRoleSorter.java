package org.twins.core.featurer.space.sorter;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchSorter;

@FeaturerType(id = FeaturerTwins.TYPE_66,
        name = "SpaceRoleSorter",
        description = "Order space role search")
public abstract class SpaceRoleSorter extends SearchSorter<SpaceRoleEntity> {
}
