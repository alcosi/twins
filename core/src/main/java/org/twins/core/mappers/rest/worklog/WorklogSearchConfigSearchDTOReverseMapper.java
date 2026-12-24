package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.WorklogSearchConfigSearch;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchConfigSearchDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchConfigSearchDTOv1, WorklogSearchConfigSearch> {

    @Override
    public void map(WorklogSearchConfigSearchDTOv1 src, WorklogSearchConfigSearch dst, MapperContext mapperContext) throws Exception {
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
