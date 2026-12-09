package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.user.UserSearchConfigDuplicate;
import org.twins.core.dto.rest.user.UserSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class UserSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchConfigDuplicateDTOv1, UserSearchConfigDuplicate> {

    @Override
    public void map(UserSearchConfigDuplicateDTOv1 src, UserSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
