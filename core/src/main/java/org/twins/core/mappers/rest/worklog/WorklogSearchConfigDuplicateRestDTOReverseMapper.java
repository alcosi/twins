package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.WorklogSearchConfigDuplicate;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchConfigDuplicateDTOv1, WorklogSearchConfigDuplicate> {

    @Override
    public void map(WorklogSearchConfigDuplicateDTOv1 src, WorklogSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()));
        dst
                .setOriginalEntityId(src.getOriginalWorklogSearchConfigId());
    }
}
