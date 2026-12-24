package org.twins.core.mappers.rest.user;

import org.springframework.stereotype.Component;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.domain.searchconfig.UserSearchPredicateCreate;
import org.twins.core.dto.rest.user.UserSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class UserSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchPredicateCreateDTOv1, UserSearchPredicateCreate> {

    @Override
    public void map(UserSearchPredicateCreateDTOv1 src, UserSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setUserSearchPredicate(new UserSearchPredicateEntity()
                .setUserSearchId(src.getSearchId())
                .setUserFinderFeaturerId(src.getFinderFeaturerId())
                .setUserFinderParams(src.getFinderParams()));
    }
}
