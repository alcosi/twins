package org.twins.core.mappers.rest.user;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.UserSearchPredicateSearch;
import org.twins.core.dto.rest.user.UserSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class UserSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<UserSearchPredicateSearchDTOv1, UserSearchPredicateSearch> {

    @Override
    public void map(UserSearchPredicateSearchDTOv1 src, UserSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
