package org.twins.core.mappers.rest.user;

import org.springframework.stereotype.Component;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.domain.searchconfig.UserSearchConfigCreate;
import org.twins.core.dto.rest.user.UserSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class UserSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchConfigCreateDTOv1, UserSearchConfigCreate> {

    @Override
    public void map(UserSearchConfigCreateDTOv1 src, UserSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setUserSearchConfig(new UserSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setUserSorterFeaturerId(src.getSorterFeaturerId())
                .setUserSorterParams(src.getSorterParams()));
    }
}
