package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;

@Component
@RequiredArgsConstructor
public class TwinClassFieldSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateEntity, TwinClassFieldSearchPredicateDTOv1> {

    @MapperModePointerBinding(modes = FeaturerMode.TwinClassFieldSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinClassFieldSearchPredicateEntity src, TwinClassFieldSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setFieldFinderFeaturerId(src.getFieldFinderFeaturerId())
                .setFieldFinderParams(src.getFieldFinderParams());
        if (mapperContext.hasModeButNot(FeaturerMode.TwinClassFieldSearchPredicate2FeaturerMode.HIDE)) {
            featurerParametrizedRestDTOMapper.postpone(src.getFieldFinderFeaturerId(), src.getFieldFinderParams(), mapperContext.forkOnPoint(FeaturerMode.TwinClassFieldSearchPredicate2FeaturerMode.SHORT));
        }
    }
}
