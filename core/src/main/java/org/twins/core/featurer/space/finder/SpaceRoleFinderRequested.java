package org.twins.core.featurer.space.finder;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamString;
import org.twins.core.exception.ErrorCodeTwins;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Base for space role finders that read their scope from the runtime named request params
 * (the "requested" family, mirrors {@link org.twins.core.featurer.twin.finder.TwinFinderRequested}).
 * The param key itself is a featurer param ({@code paramKey} on the concrete finder), and the
 * {@code required} featurer param decides whether a missing value fails the search or is skipped.
 */
@Slf4j
public abstract class SpaceRoleFinderRequested extends SpaceRoleFinder {
    public static final String PARAM_TWIN_ID = "twinId";
    public static final String PARAM_TWIN_CLASS_ID = "twinClassId";

    @FeaturerParam(name = "Required", description = "", order = 10, optional = true, defaultValue = "true")
    public static final FeaturerParamBoolean required = new FeaturerParamBoolean("required");

    /**
     * Reads the named request param pointed to by paramKey. A missing value fails when the
     * required featurer param is on, otherwise yields null.
     */
    public static String getRequestedParam(FeaturerParamString paramKey, Properties properties, Map<String, String> namedParamsMap) throws ServiceException {
        String paramKeyStr = paramKey.extract(properties);
        String paramValue = namedParamsMap == null ? null : namedParamsMap.get(paramKeyStr);
        if (StringUtils.isBlank(paramValue))
            if (required.extract(properties))
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_PARAM_MISSED, "search param[" + paramKeyStr + "] missed");
            else
                return null;
        return paramValue;
    }

    public Set<UUID> getRequestedIds(FeaturerParamString paramKey, Properties properties, Map<String, String> namedParamsMap) throws ServiceException {
        String paramValue = getRequestedParam(paramKey, properties, namedParamsMap);
        if (paramValue == null)
            return null;
        Set<UUID> ret = null;
        try {
            ret = Arrays.stream(paramValue.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(UUID::fromString)
                    .collect(Collectors.toSet());
        } catch (Exception e) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "search param[" + paramKey.extract(properties) + "] is not uuid (or uuid list)");
        }
        return ret;
    }

    public UUID getRequestedId(FeaturerParamString paramKey, Properties properties, Map<String, String> namedParamsMap) throws ServiceException {
        String paramValue = getRequestedParam(paramKey, properties, namedParamsMap);
        if (paramValue == null)
            return null;
        UUID ret = null;
        try {
            ret = UUID.fromString(paramValue);
        } catch (Exception e) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "search param[" + paramKey.extract(properties) + "] is not uuid (or uuid list)");
        }
        return ret;
    }
}
