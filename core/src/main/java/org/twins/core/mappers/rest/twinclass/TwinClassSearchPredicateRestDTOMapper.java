package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassSearchPredicateMode;
import org.twins.core.service.twinclass.TwinClassSearchPredicateService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinClassSearchPredicateMode.class)
public class TwinClassSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinClassSearchPredicateEntity, TwinClassSearchPredicateDTOv1> {
    private final TwinClassSearchPredicateService twinClassSearchPredicateService;

    @MapperModePointerBinding(modes = FeaturerMode.TwinClassSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = TwinClassSearchConfigMode.TwinClassSearchPredicate2TwinClassSearchMode.class)
    private final TwinClassSearchConfigRestDTOMapper twinClassSearchConfigRestDTOMapper;

    @Override
    public void map(TwinClassSearchPredicateEntity src, TwinClassSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinClassSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getTwinClassSearchId())
                        .setFinderFeaturerId(src.getClassFinderFeaturerId())
                        .setFinderParams(src.getClassFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getTwinClassSearchId());
        }
        if (src.getClassFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinClassSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getClassFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getClassFinderFeaturerId(), src.getClassFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinClassSearchPredicate2FeaturerMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinClassSearchConfigMode.TwinClassSearchPredicate2TwinClassSearchMode.HIDE) && src.getTwinClassSearchId() != null) {
            twinClassSearchPredicateService.loadTwinClassSearch(src);
            twinClassSearchConfigRestDTOMapper.postpone(src.getTwinClassSearch(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinClassSearchConfigMode.TwinClassSearchPredicate2TwinClassSearchMode.SHORT)));
        }
    }
}
