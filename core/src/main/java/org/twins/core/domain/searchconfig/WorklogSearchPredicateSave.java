package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class WorklogSearchPredicateSave {
    private WorklogSearchPredicateEntity worklogSearchPredicate;
}
