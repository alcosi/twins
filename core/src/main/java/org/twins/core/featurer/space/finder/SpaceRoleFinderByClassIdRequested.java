package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamString;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleSearch;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6503,
        name = "By class id (requested)",
        description = "Scope space role search by twin class ids given via runtime params")
public class SpaceRoleFinderByClassIdRequested extends SpaceRoleFinderRequested {
    @FeaturerParam(name = "Param key", description = "", order = 1, optional = true, defaultValue = PARAM_TWIN_CLASS_ID)
    public static final FeaturerParamString paramKey = new FeaturerParamString("paramKey");

    @FeaturerParam(name = "Exclude", description = "", optional = true, defaultValue = "false")
    public static final FeaturerParamBoolean exclude = new FeaturerParamBoolean("exclude");

    @Override
    public void concatSearch(Properties properties, SpaceRoleSearch search, Map<String, String> namedParamsMap) throws ServiceException {
        Set<UUID> classIdSet = getRequestedIds(paramKey, properties, namedParamsMap);
        if (CollectionUtils.isEmpty(classIdSet)) {
            return;
        }
        search.addTwinClassId(classIdSet, exclude.extract(properties));
    }
}
