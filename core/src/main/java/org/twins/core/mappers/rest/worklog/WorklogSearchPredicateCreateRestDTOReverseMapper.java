package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateCreate;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchPredicateCreateDTOv1, WorklogSearchPredicateCreate> {

    @Override
    public void map(WorklogSearchPredicateCreateDTOv1 src, WorklogSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setWorklogSearchPredicate(new WorklogSearchPredicateEntity()
                .setWorklogSearchId(src.getSearchId())
                .setWorklogFinderFeaturerId(src.getFinderFeaturerId())
                .setWorklogFinderParams(src.getFinderParams()));
    }
}
