package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamString;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6702,
        name = "By twin id (requested)",
        description = "Scope space role user search by the space twin id given via runtime param")
public class SpaceRoleUserFinderByTwinIdRequested extends SpaceRoleUserFinderRequested {
    @FeaturerParam(name = "Param key", description = "", order = 1, optional = true, defaultValue = PARAM_TWIN_ID)
    public static final FeaturerParamString paramKey = new FeaturerParamString("paramKey");

    @FeaturerParam(name = "Exclude", description = "", order = 2, optional = true, defaultValue = "false")
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @Override
    public void concatSearch(Properties properties, SpaceRoleUserSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        UUID twinId = getRequestedId(paramKey, properties, namedParamsMap);
        if (twinId == null) { // required=false and the param is missed — no restriction
            return;
        }
        search.addTwinId(twinId, exclude.extract(properties));
    }
}
