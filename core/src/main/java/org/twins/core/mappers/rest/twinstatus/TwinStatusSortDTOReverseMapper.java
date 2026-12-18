package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.dto.rest.twinstatus.TwinStatusSortDTOv1;
import org.twins.core.enums.sort.TwinStatusSortField;
import org.twins.core.mappers.rest.SortDTOReverseMapper;

@Component
public class TwinStatusSortDTOReverseMapper extends SortDTOReverseMapper<TwinStatusSortDTOv1, TwinStatusSortField> {
    @Override
    protected TwinStatusSortField sortField(TwinStatusSortDTOv1 dto) {
        return dto.getSortField();
    }
}
