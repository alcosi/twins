package org.twins.core.mappers.rest.space;

import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.dto.rest.space.SpaceRoleUserSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class SpaceRoleUserSearchDTOReverseMapper extends RestSimpleDTOMapper<SpaceRoleUserSearchDTOv1, SpaceRoleUserSearch> {
    @Override
    public void map(SpaceRoleUserSearchDTOv1 src, SpaceRoleUserSearch dst, MapperContext mapperContext) {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setTwinIdList(src.getTwinIdList())
                .setTwinIdExcludeList(src.getTwinIdExcludeList())
                .setSpaceRoleIdList(src.getSpaceRoleIdList())
                .setSpaceRoleIdExcludeList(src.getSpaceRoleIdExcludeList())
                .setUserIdList(src.getUserIdList())
                .setUserIdExcludeList(src.getUserIdExcludeList())
                .setUserNameLikeList(src.getUserNameLikeList())
                .setUserNameNotLikeList(src.getUserNameNotLikeList());
    }
}
