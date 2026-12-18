package org.twins.core.featurer.twinstatus.finder;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchFinder;

@FeaturerType(id = FeaturerTwins.TYPE_61,
        name = "TwinStatusFinder",
        description = "Find twin statuses")
public abstract class TwinStatusFinder extends SearchFinder<TwinStatusSearch> {
}
