package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchPredicateSearch;
import org.twins.core.dto.rest.twin.TwinSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchPredicateSearchDTOv1, TwinSearchPredicateSearch> {

    @Override
    public void map(TwinSearchPredicateSearchDTOv1 src, TwinSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setDescriptionLikeList(src.getDescriptionLikeList())
                .setDescriptionNotLikeList(src.getDescriptionNotLikeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
