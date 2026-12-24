package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateSearch;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchPredicateSearchDTOv1, TwinClassSearchPredicateSearch> {

    @Override
    public void map(TwinClassSearchPredicateSearchDTOv1 src, TwinClassSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
