package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.domain.searchconfig.WorklogSearchConfigUpdate;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchConfigUpdateDTOv1, WorklogSearchConfigUpdate> {

    @Override
    public void map(WorklogSearchConfigUpdateDTOv1 src, WorklogSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setWorklogSearchConfig(new WorklogSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setWorklogSorterFeaturerId(src.getSorterFeaturerId())
                .setWorklogSorterParams(src.getSorterParams()));
    }
}
