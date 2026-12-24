package org.twins.core.featurer.space.finder;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.domain.search.SpaceRoleSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchFinder;

@FeaturerType(id = FeaturerTwins.TYPE_65,
        name = "SpaceRoleFinder",
        description = "Find space roles")
public abstract class SpaceRoleFinder extends SearchFinder<SpaceRoleSearch> {
}
