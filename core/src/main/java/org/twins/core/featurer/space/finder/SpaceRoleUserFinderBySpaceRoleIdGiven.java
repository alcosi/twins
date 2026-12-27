package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.params.FeaturerParamUUIDSetTwinsSpaceRoleId;

import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6704,
        name = "By space role id (given)",
        description = "Scope space role user search by given space role ids")
public class SpaceRoleUserFinderBySpaceRoleIdGiven extends SpaceRoleUserFinder {
    @FeaturerParam(name = "Space role ids", description = "", order = 1)
    public static final FeaturerParamUUIDSetTwinsSpaceRoleId spaceRoleIds = new FeaturerParamUUIDSetTwinsSpaceRoleId("spaceRoleIds");

    @FeaturerParam(name = "Exclude", description = "", optional = true, defaultValue = "false", order = 2)
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @Override
    public void concatSearch(Properties properties, SpaceRoleUserSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        search.addSpaceRoleId(spaceRoleIds.extract(properties), exclude.extract(properties));
    }
}
