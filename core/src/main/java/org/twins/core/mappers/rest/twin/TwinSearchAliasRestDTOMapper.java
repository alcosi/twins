package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.dto.rest.twin.TwinSearchAliasDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchAliasMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinSearchAliasMode.class)
public class TwinSearchAliasRestDTOMapper extends RestSimpleDTOMapper<TwinSearchAliasEntity, TwinSearchAliasDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinSearchAlias2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinSearchAliasEntity src, TwinSearchAliasDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinSearchAliasMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setAlias(src.getAlias())
                        .setTwinSearchDetectorFeaturerId(src.getTwinSearchDetectorFeaturerId())
                        .setTwinSearchDetectorParams(src.getTwinSearchDetectorParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setAlias(src.getAlias());
        }
        if (src.getTwinSearchDetectorFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinSearchAlias2FeaturerMode.HIDE)) {
            dst.setTwinSearchDetectorFeaturerId(src.getTwinSearchDetectorFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getTwinSearchDetectorFeaturerId(), src.getTwinSearchDetectorParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinSearchAlias2FeaturerMode.SHORT)));
        }
    }
}
