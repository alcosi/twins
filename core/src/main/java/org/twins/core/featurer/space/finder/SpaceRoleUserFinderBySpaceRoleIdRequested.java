package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamString;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6703,
        name = "By space role id (requested)",
        description = "Scope space role user search by space role ids given via runtime params")
public class SpaceRoleUserFinderBySpaceRoleIdRequested extends SpaceRoleUserFinderRequested {
    @FeaturerParam(name = "Param key", description = "", order = 1, optional = true, defaultValue = PARAM_SPACE_ROLE_ID)
    public static final FeaturerParamString paramKey = new FeaturerParamString("paramKey");

    @FeaturerParam(name = "Exclude", description = "", optional = true, defaultValue = "false")
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @Override
    public void concatSearch(Properties properties, SpaceRoleUserSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        Set<UUID> spaceRoleIdSet = getRequestedIds(paramKey, properties, namedParamsMap);
        if (CollectionUtils.isEmpty(spaceRoleIdSet)) {
            return;
        }
        search.addSpaceRoleId(spaceRoleIdSet, exclude.extract(properties));
    }
}
