package org.twins.core.featurer.datalist.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamUUIDSet;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.DataListOptionSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_5104,
        name = "By data list id (given)",
        description = "Scope data list option search by given data list ids")
public class DataListOptionFinderByDataListIdGiven extends DataListOptionFinder {
    @FeaturerParam(name = "Data list ids", description = "", order = 1)
    public static final FeaturerParamUUIDSet dataListIds = new FeaturerParamUUIDSet("dataListIds");

    @FeaturerParam(name = "Exclude", description = "", optional = true, defaultValue = "false", order = 2)
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @Override
    public void concatSearch(Properties properties, DataListOptionSearch optionSearch, Map<String, String> namedParamsMap) throws ServiceException {
        boolean excludeFlag = exclude.extract(properties);
        for (UUID dataListId : dataListIds.extract(properties)) {
            optionSearch.addDataListId(dataListId, excludeFlag);
        }
    }
}
