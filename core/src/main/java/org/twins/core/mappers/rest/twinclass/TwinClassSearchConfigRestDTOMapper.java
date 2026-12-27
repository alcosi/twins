package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassSearchConfigMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinClassSearchConfigMode.class)
public class TwinClassSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinClassSearchEntity, TwinClassSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinClassSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinClassSearchEntity src, TwinClassSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinClassSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getClassSorterFeaturerId())
                        .setSorterParams(src.getClassSorterParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getClassSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinClassSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getClassSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getClassSorterFeaturerId(), src.getClassSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinClassSearch2FeaturerMode.SHORT)));
        }
    }
}
