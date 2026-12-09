package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twin.TwinSearchConfigSearch;
import org.twins.core.dto.rest.twin.TwinSearchConfigSearchDTOv1;
import org.twins.core.mappers.rest.DataTimeRangeDTOReverseMapper;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinSearchConfigSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigSearchDTOv1, TwinSearchConfigSearch> {
    private final DataTimeRangeDTOReverseMapper dataTimeRangeDTOReverseMapper;

    @Override
    public void map(TwinSearchConfigSearchDTOv1 src, TwinSearchConfigSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setNameLikeList(src.getNameLikeList())
                .setNameNotLikeList(src.getNameNotLikeList())
                .setDescriptionLikeList(src.getDescriptionLikeList())
                .setDescriptionNotLikeList(src.getDescriptionNotLikeList())
                .setForceSorting(src.getForceSorting())
                .setPermissionIdList(src.getPermissionIdList())
                .setPermissionIdExcludeList(src.getPermissionIdExcludeList())
                .setTwinSearchAliasIdList(src.getTwinSearchAliasIdList())
                .setTwinSearchAliasIdExcludeList(src.getTwinSearchAliasIdExcludeList())
                .setHeadTwinSearchIdList(src.getHeadTwinSearchIdList())
                .setHeadTwinSearchIdExcludeList(src.getHeadTwinSearchIdExcludeList())
                .setExecutorFeaturerIdList(src.getExecutorFeaturerIdList())
                .setExecutorFeaturerIdExcludeList(src.getExecutorFeaturerIdExcludeList())
                .setCreatedAt(dataTimeRangeDTOReverseMapper.convert(src.getCreatedAt()));
    }
}
