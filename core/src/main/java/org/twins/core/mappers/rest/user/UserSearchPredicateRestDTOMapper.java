package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.dto.rest.user.UserSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserSearchPredicateMode;
import org.twins.core.service.user.UserSearchPredicateService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = UserSearchPredicateMode.class)
public class UserSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<UserSearchPredicateEntity, UserSearchPredicateDTOv1> {
    private final UserSearchPredicateService userSearchPredicateService;

    @MapperModePointerBinding(modes = FeaturerMode.UserSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = UserSearchConfigMode.UserSearchPredicate2UserSearchMode.class)
    private final UserSearchConfigRestDTOMapper userSearchConfigRestDTOMapper;

    @Override
    public void map(UserSearchPredicateEntity src, UserSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(UserSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getUserSearchId())
                        .setFinderFeaturerId(src.getUserFinderFeaturerId())
                        .setFinderParams(src.getUserFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getUserSearchId());
        }
        if (src.getUserFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.UserSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getUserFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getUserFinderFeaturerId(), src.getUserFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.UserSearchPredicate2FeaturerMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(UserSearchConfigMode.UserSearchPredicate2UserSearchMode.HIDE) && src.getUserSearchId() != null) {
            userSearchPredicateService.loadUserSearch(src);
            userSearchConfigRestDTOMapper.postpone(src.getUserSearch(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserSearchConfigMode.UserSearchPredicate2UserSearchMode.SHORT)));
        }
    }
}
