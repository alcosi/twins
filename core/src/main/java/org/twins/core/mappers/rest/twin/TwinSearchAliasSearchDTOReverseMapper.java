package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchAliasSearch;
import org.twins.core.dto.rest.twin.TwinSearchAliasSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchAliasSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchAliasSearchDTOv1, TwinSearchAliasSearch> {

    @Override
    public void map(TwinSearchAliasSearchDTOv1 src, TwinSearchAliasSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setAliasLikeList(src.getAliasLikeList())
                .setAliasNotLikeList(src.getAliasNotLikeList())
                .setTwinSearchDetectorFeaturerIdList(src.getTwinSearchDetectorFeaturerIdList())
                .setTwinSearchDetectorFeaturerIdExcludeList(src.getTwinSearchDetectorFeaturerIdExcludeList());
    }
}
