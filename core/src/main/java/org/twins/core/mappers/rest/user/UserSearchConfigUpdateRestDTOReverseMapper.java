package org.twins.core.mappers.rest.user;

import org.springframework.stereotype.Component;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.domain.searchconfig.UserSearchConfigUpdate;
import org.twins.core.dto.rest.user.UserSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class UserSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchConfigUpdateDTOv1, UserSearchConfigUpdate> {

    @Override
    public void map(UserSearchConfigUpdateDTOv1 src, UserSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setUserSearchConfig(new UserSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setUserSorterFeaturerId(src.getSorterFeaturerId())
                .setUserSorterParams(src.getSorterParams()));
    }
}
