package org.twins.core.mappers.rest.worklog;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.WorklogSearchConfigMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = WorklogSearchConfigMode.class)
public class WorklogSearchConfigRestDTOMapper extends RestSimpleDTOMapper<WorklogSearchEntity, WorklogSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.WorklogSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(WorklogSearchEntity src, WorklogSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(WorklogSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getWorklogSorterFeaturerId())
                        .setSorterParams(src.getWorklogSorterParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getWorklogSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.WorklogSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getWorklogSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getWorklogSorterFeaturerId(), src.getWorklogSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.WorklogSearch2FeaturerMode.SHORT)));
        }
    }
}
