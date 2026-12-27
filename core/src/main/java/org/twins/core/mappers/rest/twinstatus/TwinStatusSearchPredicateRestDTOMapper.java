package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinStatusSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinStatusSearchPredicateMode;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinStatusSearchPredicateMode.class)
public class TwinStatusSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinStatusSearchPredicateEntity, TwinStatusSearchPredicateDTOv1> {
    private final TwinStatusSearchPredicateService twinStatusSearchPredicateService;

    @MapperModePointerBinding(modes = FeaturerMode.TwinStatusSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = TwinStatusSearchConfigMode.TwinStatusSearchPredicate2TwinStatusSearchMode.class)
    private final TwinStatusSearchConfigRestDTOMapper twinStatusSearchConfigRestDTOMapper;

    @Override
    public void map(TwinStatusSearchPredicateEntity src, TwinStatusSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinStatusSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getTwinStatusSearchId())
                        .setFinderFeaturerId(src.getStatusFinderFeaturerId())
                        .setFinderParams(src.getStatusFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getTwinStatusSearchId());
        }
        if (src.getStatusFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinStatusSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getStatusFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getStatusFinderFeaturerId(), src.getStatusFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinStatusSearchPredicate2FeaturerMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinStatusSearchConfigMode.TwinStatusSearchPredicate2TwinStatusSearchMode.HIDE) && src.getTwinStatusSearchId() != null) {
            twinStatusSearchPredicateService.loadTwinStatusSearch(src);
            twinStatusSearchConfigRestDTOMapper.postpone(src.getTwinStatusSearch(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinStatusSearchConfigMode.TwinStatusSearchPredicate2TwinStatusSearchMode.SHORT)));
        }
    }
}
