package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.DataListOptionSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = DataListOptionSearchConfigMode.class)
public class DataListOptionSearchConfigRestDTOMapper extends RestSimpleDTOMapper<DataListOptionSearchEntity, DataListOptionSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.DataListOptionSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(DataListOptionSearchEntity src, DataListOptionSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(DataListOptionSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getOptionSorterFeaturerId())
                        .setSorterParams(src.getOptionSorterParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getOptionSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.DataListOptionSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getOptionSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getOptionSorterFeaturerId(), src.getOptionSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.DataListOptionSearch2FeaturerMode.SHORT)));
        }
    }
}
