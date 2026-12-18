package org.twins.core.featurer.twinstatus.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6101,
        name = "Stub",
        description = "")
public class TwinStatusFinderStub extends TwinStatusFinder {
    @Override
    public void concatSearch(Properties properties, TwinStatusSearch search, Map<String, String> namedParamsMap) throws ServiceException {
    }
}
