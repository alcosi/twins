package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dto.rest.worklog.WorklogSortDTOv1;
import org.twins.core.enums.sort.WorklogSortField;
import org.twins.core.mappers.rest.SortDTOReverseMapper;

@Component
public class WorklogSortDTOReverseMapper extends SortDTOReverseMapper<WorklogSortDTOv1, WorklogSortField> {
    @Override
    protected WorklogSortField sortField(WorklogSortDTOv1 dto) {
        return dto.getSortField();
    }
}
