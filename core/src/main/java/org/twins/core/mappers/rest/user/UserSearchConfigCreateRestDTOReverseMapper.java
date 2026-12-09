package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.user.UserSearchConfigCreate;
import org.twins.core.dto.rest.user.UserSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class UserSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchConfigCreateDTOv1, UserSearchConfigCreate> {

    @Override
    public void map(UserSearchConfigCreateDTOv1 src, UserSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
