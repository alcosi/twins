package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigSearch;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchConfigSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigSearchDTOv1, TwinStatusSearchConfigSearch> {

    @Override
    public void map(TwinStatusSearchConfigSearchDTOv1 src, TwinStatusSearchConfigSearch dst, MapperContext mapperContext) throws Exception {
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
