package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6501,
        name = "Stub",
        description = "")
public class SpaceRoleFinderStub extends SpaceRoleFinder {
    @Override
    public void concatSearch(Properties properties, SpaceRoleSearch search, Map<String, String> namedParamsMap) throws ServiceException {
    }
}
