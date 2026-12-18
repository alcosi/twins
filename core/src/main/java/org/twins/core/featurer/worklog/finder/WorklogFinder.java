package org.twins.core.featurer.worklog.finder;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchFinder;

@FeaturerType(id = FeaturerTwins.TYPE_12,
        name = "WorklogFinder",
        description = "Find worklog entries")
public abstract class WorklogFinder extends SearchFinder<WorklogSearch> {
    public static final String PARAM_CURRENT_TWIN_ID = "twinId";
    public static final String PARAM_CURRENT_USER_ID = "userId";
}
