package org.twins.core.featurer.twinstatus.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamUUIDSet;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.params.FeaturerParamUUIDSetTwinsClassId;

import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6102,
        name = "By class id (given)",
        description = "Scope twin status search by given twin class ids")
public class TwinStatusFinderByClassIdGiven extends TwinStatusFinder {
    @FeaturerParam(name = "Class ids", description = "", order = 1)
    public static final FeaturerParamUUIDSet classIds = new FeaturerParamUUIDSetTwinsClassId("classIds");

    @FeaturerParam(name = "Exclude", description = "", optional = true, defaultValue = "false", order = 2)
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @FeaturerParam(name = "Search extends", description = "When true, also include statuses of child classes", optional = true, defaultValue = "false", order = 3)
    public static final FeaturerParamBoolean searchExtends = new FeaturerParamBoolean("searchExtends");

    @Override
    public void concatSearch(Properties properties, TwinStatusSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        search.addTwinClassId(classIds.extract(properties), searchExtends.extract(properties), exclude.extract(properties));
    }
}
