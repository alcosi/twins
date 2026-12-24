package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateDuplicate;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchPredicateDuplicateDTOv1, WorklogSearchPredicateDuplicate> {

    @Override
    public void map(WorklogSearchPredicateDuplicateDTOv1 src, WorklogSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalWorklogSearchPredicateId())
                .setNewParentEntityId(src.getNewWorklogSearchConfigId());
    }
}
