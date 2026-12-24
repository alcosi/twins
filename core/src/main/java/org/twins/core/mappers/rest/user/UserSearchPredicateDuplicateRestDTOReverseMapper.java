package org.twins.core.mappers.rest.user;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.UserSearchPredicateDuplicate;
import org.twins.core.dto.rest.user.UserSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class UserSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchPredicateDuplicateDTOv1, UserSearchPredicateDuplicate> {

    @Override
    public void map(UserSearchPredicateDuplicateDTOv1 src, UserSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalUserSearchPredicateId())
                .setNewParentEntityId(src.getNewUserSearchConfigId());
    }
}
