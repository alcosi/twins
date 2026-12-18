package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dto.rest.worklog.WorklogCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogCreateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogCreateDTOv1, WorklogEntity> {

    @Override
    public void map(WorklogCreateDTOv1 src, WorklogEntity dst, MapperContext mapperContext) throws Exception {
        dst
                .setTwinId(src.getTwinId())
                .setMinutesSpent(src.getMinutesSpent())
                .setDescription(src.getDescription())
                .setUserId(src.getUserId())
                .setLoggedAt(src.getLoggedAt());
    }
}
