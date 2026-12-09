package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.user.UserSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.UserSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class UserSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<UserSearchEntity, UserSearchConfigGroupField>, UserSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<UserSearchEntity, UserSearchConfigGroupField> src, UserSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(UserSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(UserSearchConfigGroupField.sorterFeaturerId))
            dst.setSorterFeaturerId(entity.getUserSorterFeaturerId());
    }
}
