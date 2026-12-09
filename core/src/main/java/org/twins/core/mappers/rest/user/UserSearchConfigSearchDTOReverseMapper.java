package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.user.UserSearchConfigSearch;
import org.twins.core.dto.rest.user.UserSearchConfigSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class UserSearchConfigSearchDTOReverseMapper extends RestSimpleDTOMapper<UserSearchConfigSearchDTOv1, UserSearchConfigSearch> {

    @Override
    public void map(UserSearchConfigSearchDTOv1 src, UserSearchConfigSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setNameLikeList(src.getNameLikeList())
                .setNameNotLikeList(src.getNameNotLikeList())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerIdList(src.getSorterFeaturerIdList())
                .setSorterFeaturerIdExcludeList(src.getSorterFeaturerIdExcludeList());
    }
}
