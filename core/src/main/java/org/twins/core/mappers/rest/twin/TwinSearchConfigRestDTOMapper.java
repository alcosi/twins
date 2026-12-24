package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dto.rest.twin.TwinSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchConfigMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinSearchConfigMode.class)
public class TwinSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinSearchEntity, TwinSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinSearchEntity src, TwinSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setDomainId(src.getDomainId())
                        .setName(src.getName())
                        .setDescription(src.getDescription())
                        .setPermissionId(src.getPermissionId())
                        .setTwinSearchAliasId(src.getTwinSearchAliasId())
                        .setForceSorting(src.getForceSorting())
                        .setHeadTwinSearchId(src.getHeadTwinSearchId())
                        .setCreatedAt(src.getCreatedAt())
                        .setTwinSearchExecutorFeaturerId(src.getTwinSearchExecutorFeaturerId())
                        .setTwinSearchExecutorParams(src.getTwinSearchExecutorParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getTwinSearchExecutorFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinSearch2FeaturerMode.HIDE)) {
            dst.setTwinSearchExecutorFeaturerId(src.getTwinSearchExecutorFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getTwinSearchExecutorFeaturerId(), src.getTwinSearchExecutorParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinSearch2FeaturerMode.SHORT)));
        }
    }
}
