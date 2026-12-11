package org.twins.core.featurer.worklog.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_1201,
        name = "Stub",
        description = "")
public class WorklogFinderStub extends WorklogFinder {
    @Override
    public void concatSearch(Properties properties, WorklogSearch worklogSearch, Map<String, String> namedParamsMap) throws ServiceException {
    }
}
