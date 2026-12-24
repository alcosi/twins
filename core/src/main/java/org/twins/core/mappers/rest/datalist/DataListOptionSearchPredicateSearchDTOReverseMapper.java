package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateSearch;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchPredicateSearchDTOv1, DataListOptionSearchPredicateSearch> {

    @Override
    public void map(DataListOptionSearchPredicateSearchDTOv1 src, DataListOptionSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
