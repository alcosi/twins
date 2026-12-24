package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassFieldSearchPredicateMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinClassFieldSearchPredicateMode.class)
public class TwinClassFieldSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateEntity, TwinClassFieldSearchPredicateDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinClassFieldSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinClassFieldSearchPredicateEntity src, TwinClassFieldSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinClassFieldSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getTwinClassFieldSearchId())
                        .setFinderFeaturerId(src.getFieldFinderFeaturerId())
                        .setFinderParams(src.getFieldFinderParams());
                dst
                        .setFieldFinderFeaturerId(src.getFieldFinderFeaturerId())
                        .setFieldFinderParams(src.getFieldFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getTwinClassFieldSearchId());
        }
        if (src.getFieldFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinClassFieldSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getFieldFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getFieldFinderFeaturerId(), src.getFieldFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinClassFieldSearchPredicate2FeaturerMode.SHORT)));
        }
    }
}
