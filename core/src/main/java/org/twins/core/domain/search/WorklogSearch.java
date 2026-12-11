package org.twins.core.domain.search;

import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.date.DataTimeRange;
import org.cambium.common.date.DateRange;
import org.cambium.common.math.IntegerRange;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dao.worklog.WorklogSearchEntity;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@FieldNameConstants
public class WorklogSearch extends EntitySearch<WorklogEntity> implements ConfiguredSearchHolder<WorklogSearchEntity> {
    @SearchFilter
    private Set<UUID> idList;

    @SearchFilter(exclude = true)
    private Set<UUID> idExcludeList;

    @SearchFilter
    private Set<UUID> twinIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> twinIdExcludeList;

    @SearchFilter
    private Set<UUID> userIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> userIdExcludeList;

    @SearchFilter
    private Set<UUID> authorUserIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> authorUserIdExcludeList;

    @SearchFilter
    private Set<String> descriptionLikeList;

    @SearchFilter(exclude = true)
    private Set<String> descriptionNotLikeList;

    /** Business date the work was done. */
    @SearchFilter
    private DateRange loggedAt;

    @SearchFilter
    private DataTimeRange changedAt;

    @SearchFilter
    private IntegerRange minutesSpent;

    private WorklogSearchEntity configuredSearch;
    private boolean emptySearch = false;
}
