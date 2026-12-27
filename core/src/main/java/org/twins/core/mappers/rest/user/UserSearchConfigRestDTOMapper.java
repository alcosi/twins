package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dto.rest.user.UserSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserSearchConfigMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = UserSearchConfigMode.class)
public class UserSearchConfigRestDTOMapper extends RestSimpleDTOMapper<UserSearchEntity, UserSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.UserSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(UserSearchEntity src, UserSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(UserSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getUserSorterFeaturerId())
                        .setSorterParams(src.getUserSorterParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getUserSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.UserSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getUserSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getUserSorterFeaturerId(), src.getUserSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.UserSearch2FeaturerMode.SHORT)));
        }
    }
}
