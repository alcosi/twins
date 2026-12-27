package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.dto.rest.twin.TwinSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchPredicateMode;
import org.twins.core.service.search.TwinSearchPredicateService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinSearchPredicateMode.class)
public class TwinSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinSearchPredicateEntity, TwinSearchPredicateDTOv1> {
    private final TwinSearchPredicateService twinSearchPredicateService;

    @MapperModePointerBinding(modes = FeaturerMode.TwinSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = TwinSearchConfigMode.TwinSearchPredicate2TwinSearchMode.class)
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;

    @Override
    public void map(TwinSearchPredicateEntity src, TwinSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getTwinSearchId())
                        .setDescription(src.getDescription())
                        .setFinderFeaturerId(src.getTwinFinderFeaturerId())
                        .setFinderParams(src.getTwinFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getTwinSearchId());
        }
        if (src.getTwinFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getTwinFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getTwinFinderFeaturerId(), src.getTwinFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinSearchPredicate2FeaturerMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinSearchConfigMode.TwinSearchPredicate2TwinSearchMode.HIDE) && src.getTwinSearchId() != null) {
            twinSearchPredicateService.loadSearch(src);
            twinSearchConfigRestDTOMapper.postpone(src.getSearch(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinSearchConfigMode.TwinSearchPredicate2TwinSearchMode.SHORT)));
        }
    }
}
