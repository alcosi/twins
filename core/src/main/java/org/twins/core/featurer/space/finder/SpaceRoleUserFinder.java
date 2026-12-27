package org.twins.core.featurer.space.finder;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchFinder;

@FeaturerType(id = FeaturerTwins.TYPE_67,
        name = "SpaceRoleUserFinder",
        description = "Find space role users")
public abstract class SpaceRoleUserFinder extends SearchFinder<SpaceRoleUserSearch> {
    public static final String PARAM_TWIN_ID = "twinId";
    public static final String PARAM_SPACE_ROLE_ID = "spaceRoleId";
    public static final String PARAM_USER_ID = "userId";
}
