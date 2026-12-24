package org.twins.core.mappers.rest.worklog;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.WorklogSearchPredicateMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = WorklogSearchPredicateMode.class)
public class WorklogSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<WorklogSearchPredicateEntity, WorklogSearchPredicateDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.WorklogSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(WorklogSearchPredicateEntity src, WorklogSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(WorklogSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getWorklogSearchId())
                        .setFinderFeaturerId(src.getWorklogFinderFeaturerId())
                        .setFinderParams(src.getWorklogFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getWorklogSearchId());
        }
        if (src.getWorklogFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.WorklogSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getWorklogFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getWorklogFinderFeaturerId(), src.getWorklogFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.WorklogSearchPredicate2FeaturerMode.SHORT)));
        }
    }
}
