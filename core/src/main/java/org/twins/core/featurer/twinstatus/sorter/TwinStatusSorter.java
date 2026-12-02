package org.twins.core.featurer.twinstatus.sorter;

import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchSorter;

@FeaturerType(id = FeaturerTwins.TYPE_62,
        name = "TwinStatusSorter",
        description = "Order twin status search")
public abstract class TwinStatusSorter extends SearchSorter<TwinStatusEntity> {
}
