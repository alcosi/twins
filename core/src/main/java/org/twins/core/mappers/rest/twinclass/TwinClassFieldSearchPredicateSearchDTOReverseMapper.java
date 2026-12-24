package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateSearch;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateSearchDTOv1, TwinClassFieldSearchPredicateSearch> {

    @Override
    public void map(TwinClassFieldSearchPredicateSearchDTOv1 src, TwinClassFieldSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
