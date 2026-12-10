package org.twins.core.featurer.worklog.sorter;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchSorter;

@FeaturerType(id = FeaturerTwins.TYPE_14,
        name = "WorklogSorter",
        description = "Order worklog search")
public abstract class WorklogSorter extends SearchSorter<WorklogEntity> {
}
