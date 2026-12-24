package org.twins.core.mappers.rest.space;

import org.springframework.stereotype.Component;
import org.twins.core.dto.rest.space.SpaceRoleSortDTOv1;
import org.twins.core.enums.sort.SpaceRoleSortField;
import org.twins.core.mappers.rest.SortDTOReverseMapper;

@Component
public class SpaceRoleSortDTOReverseMapper extends SortDTOReverseMapper<SpaceRoleSortDTOv1, SpaceRoleSortField> {
    @Override
    protected SpaceRoleSortField sortField(SpaceRoleSortDTOv1 dto) {
        return dto.getSortField();
    }
}
