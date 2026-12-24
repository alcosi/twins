package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchConfigSearch;
import org.twins.core.dto.rest.twin.TwinSearchConfigSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchConfigSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigSearchDTOv1, TwinSearchConfigSearch> {

    @Override
    public void map(TwinSearchConfigSearchDTOv1 src, TwinSearchConfigSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setNameLikeList(src.getNameLikeList())
                .setNameNotLikeList(src.getNameNotLikeList())
                .setDescriptionLikeList(src.getDescriptionLikeList())
                .setDescriptionNotLikeList(src.getDescriptionNotLikeList())
                .setPermissionIdList(src.getPermissionIdList())
                .setPermissionIdExcludeList(src.getPermissionIdExcludeList())
                .setTwinSearchAliasIdList(src.getTwinSearchAliasIdList())
                .setTwinSearchAliasIdExcludeList(src.getTwinSearchAliasIdExcludeList())
                .setForceSorting(src.getForceSorting())
                .setHeadTwinSearchIdList(src.getHeadTwinSearchIdList())
                .setHeadTwinSearchIdExcludeList(src.getHeadTwinSearchIdExcludeList())
                .setTwinSearchExecutorFeaturerIdList(src.getTwinSearchExecutorFeaturerIdList())
                .setTwinSearchExecutorFeaturerIdExcludeList(src.getTwinSearchExecutorFeaturerIdExcludeList());
    }
}
