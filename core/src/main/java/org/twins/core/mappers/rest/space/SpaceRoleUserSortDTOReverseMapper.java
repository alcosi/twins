package org.twins.core.mappers.rest.space;

import org.springframework.stereotype.Component;
import org.twins.core.dto.rest.space.SpaceRoleUserSortDTOv1;
import org.twins.core.enums.sort.SpaceRoleUserSortField;
import org.twins.core.mappers.rest.SortDTOReverseMapper;

@Component
public class SpaceRoleUserSortDTOReverseMapper extends SortDTOReverseMapper<SpaceRoleUserSortDTOv1, SpaceRoleUserSortField> {
    @Override
    protected SpaceRoleUserSortField sortField(SpaceRoleUserSortDTOv1 dto) {
        return dto.getSortField();
    }
}
