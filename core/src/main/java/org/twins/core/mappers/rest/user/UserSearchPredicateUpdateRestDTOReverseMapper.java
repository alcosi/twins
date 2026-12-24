package org.twins.core.mappers.rest.user;

import org.springframework.stereotype.Component;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.domain.searchconfig.UserSearchPredicateUpdate;
import org.twins.core.dto.rest.user.UserSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class UserSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchPredicateUpdateDTOv1, UserSearchPredicateUpdate> {

    @Override
    public void map(UserSearchPredicateUpdateDTOv1 src, UserSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setUserSearchPredicate(new UserSearchPredicateEntity()
                .setId(src.getId())
                .setUserFinderFeaturerId(src.getFinderFeaturerId())
                .setUserFinderParams(src.getFinderParams()));
    }
}
