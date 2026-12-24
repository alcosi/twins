package org.twins.core.featurer.space.finder;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamString;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.search.SpaceRoleSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.service.twin.TwinService;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@Featurer(id = FeaturerTwins.ID_6502,
        name = "By class of requested twin",
        description = "Scope space role search by the twin class of the twin given via runtime param")
public class SpaceRoleFinderByClassOfRequestedTwin extends SpaceRoleFinderRequested {
    private final TwinService twinService;

    @FeaturerParam(name = "Param key", description = "", order = 1, optional = true, defaultValue = PARAM_TWIN_ID)
    public static final FeaturerParamString paramKey = new FeaturerParamString("paramKey");

    @Override
    public void concatSearch(Properties properties, SpaceRoleSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        UUID twinId = getRequestedId(paramKey, properties, namedParamsMap);
        if (twinId == null) { // required=false and the param is missed — no restriction
            return;
        }
        TwinEntity twin = twinService.findEntitySafe(twinId);
        search.addTwinClassId(twin.getTwinClassId(), false);
    }
}
