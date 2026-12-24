package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.params.FeaturerParamUUIDSetTwinsClassId;

import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6504,
        name = "By class id (given)",
        description = "Scope space role search by given twin class ids")
public class SpaceRoleFinderByClassIdGiven extends SpaceRoleFinder {
    @FeaturerParam(name = "Class ids", description = "", order = 1)
    public static final FeaturerParamUUIDSetTwinsClassId classIds = new FeaturerParamUUIDSetTwinsClassId("classIds");

    @FeaturerParam(name = "Exclude", description = "", optional = true, defaultValue = "false", order = 2)
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @Override
    public void concatSearch(Properties properties, SpaceRoleSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        search.addTwinClassId(classIds.extract(properties), exclude.extract(properties));
    }
}
