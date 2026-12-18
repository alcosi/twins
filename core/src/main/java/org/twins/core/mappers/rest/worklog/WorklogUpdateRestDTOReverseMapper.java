package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dto.rest.worklog.WorklogUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogUpdateDTOv1, WorklogEntity> {

    @Override
    public void map(WorklogUpdateDTOv1 src, WorklogEntity dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setMinutesSpent(src.getMinutesSpent())
                .setDescription(src.getDescription())
                .setUserId(src.getUserId())
                .setLoggedAt(src.getLoggedAt());
    }
}
