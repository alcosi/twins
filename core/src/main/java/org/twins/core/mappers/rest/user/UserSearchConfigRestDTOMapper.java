package org.twins.core.mappers.rest.user;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dto.rest.user.UserSearchConfigDTOv1;
import org.twins.core.dto.rest.user.UserSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.user.UserSearchPredicateService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class UserSearchConfigRestDTOMapper extends RestSimpleDTOMapper<UserSearchEntity, UserSearchConfigDTOv1> {
    private final UserSearchPredicateService userSearchPredicateService;

    @Override
    public void map(UserSearchEntity src, UserSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getUserSorterFeaturerId())
                .setSorterParams(src.getUserSorterParams());
        if (src.getPredicateKit() != null) {
            dst.setPredicates(src.getPredicateKit().getList().stream()
                    .map(p -> new UserSearchConfigPredicateDTOv1()
                            .setId(p.getId())
                            .setSearchId(p.getUserSearchId())
                            .setFinderFeaturerId(p.getUserFinderFeaturerId())
                            .setFinderParams(p.getUserFinderParams()))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<UserSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        userSearchPredicateService.loadPredicates(srcCollection);
    }

    @Override
    public String getObjectCacheId(UserSearchEntity src) {
        return src.getId().toString();
    }
}
