package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.user.UserSearchConfigUpdate;
import org.twins.core.dto.rest.user.UserSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class UserSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<UserSearchConfigUpdateDTOv1, UserSearchConfigUpdate> {

    @Override
    public void map(UserSearchConfigUpdateDTOv1 src, UserSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
