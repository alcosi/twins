package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateSearch;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchPredicateSearchDTOv1, WorklogSearchPredicateSearch> {

    @Override
    public void map(WorklogSearchPredicateSearchDTOv1 src, WorklogSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
