package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.DataListOptionSearchPredicateMode;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = DataListOptionSearchPredicateMode.class)
public class DataListOptionSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<DataListOptionSearchPredicateEntity, DataListOptionSearchPredicateDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.DataListOptionSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(DataListOptionSearchPredicateEntity src, DataListOptionSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(DataListOptionSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getDataListOptionSearchId())
                        .setFinderFeaturerId(src.getOptionFinderFeaturerId())
                        .setFinderParams(src.getOptionFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getDataListOptionSearchId());
        }
        if (src.getOptionFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.DataListOptionSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getOptionFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getOptionFinderFeaturerId(), src.getOptionFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.DataListOptionSearchPredicate2FeaturerMode.SHORT)));
        }
    }
}
