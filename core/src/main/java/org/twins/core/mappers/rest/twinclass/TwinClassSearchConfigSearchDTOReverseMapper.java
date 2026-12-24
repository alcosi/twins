package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigSearch;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchConfigSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigSearchDTOv1, TwinClassSearchConfigSearch> {

    @Override
    public void map(TwinClassSearchConfigSearchDTOv1 src, TwinClassSearchConfigSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setNameLikeList(src.getNameLikeList())
                .setNameNotLikeList(src.getNameNotLikeList())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerIdList(src.getSorterFeaturerIdList())
                .setSorterFeaturerIdExcludeList(src.getSorterFeaturerIdExcludeList());
    }
}
