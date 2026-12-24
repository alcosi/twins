package org.twins.core.mappers.rest.worklog;

import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.domain.searchconfig.WorklogSearchConfigCreate;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class WorklogSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchConfigCreateDTOv1, WorklogSearchConfigCreate> {

    @Override
    public void map(WorklogSearchConfigCreateDTOv1 src, WorklogSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setWorklogSearchConfig(new WorklogSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setWorklogSorterFeaturerId(src.getSorterFeaturerId())
                .setWorklogSorterParams(src.getSorterParams()));
    }
}
