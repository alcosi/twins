package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateUpdate;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchPredicateUpdateDTOv1, WorklogSearchPredicateUpdate> {

    @Override
    public void map(WorklogSearchPredicateUpdateDTOv1 src, WorklogSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setWorklogSearchPredicate(new WorklogSearchPredicateEntity()
                .setId(src.getId())
                .setWorklogFinderFeaturerId(src.getFinderFeaturerId())
                .setWorklogFinderParams(src.getFinderParams()));
    }
}
