package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinStatusSearchConfigMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinStatusSearchConfigMode.class)
public class TwinStatusSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinStatusSearchEntity, TwinStatusSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinStatusSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinStatusSearchEntity src, TwinStatusSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinStatusSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getStatusSorterFeaturerId())
                        .setSorterParams(src.getStatusSorterParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getStatusSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinStatusSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getStatusSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getStatusSorterFeaturerId(), src.getStatusSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinStatusSearch2FeaturerMode.SHORT)));
        }
    }
}
