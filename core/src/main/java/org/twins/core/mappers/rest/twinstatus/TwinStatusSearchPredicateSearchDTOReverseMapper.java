package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateSearch;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchPredicateSearchDTOv1, TwinStatusSearchPredicateSearch> {

    @Override
    public void map(TwinStatusSearchPredicateSearchDTOv1 src, TwinStatusSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
