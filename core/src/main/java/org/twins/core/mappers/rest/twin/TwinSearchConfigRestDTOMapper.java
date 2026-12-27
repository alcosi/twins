package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dto.rest.twin.TwinSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.PermissionMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchAliasMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchConfigMode;
import org.twins.core.mappers.rest.permission.PermissionRestDTOMapper;
import org.twins.core.service.twin.TwinSearchConfigService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinSearchConfigMode.class)
public class TwinSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinSearchEntity, TwinSearchConfigDTOv1> {
    private final TwinSearchConfigService twinSearchConfigService;
    private final PermissionRestDTOMapper permissionRestDTOMapper;
    private final TwinSearchAliasRestDTOMapper twinSearchAliasRestDTOMapper;

    @MapperModePointerBinding(modes = FeaturerMode.TwinSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = {
            TwinSearchConfigMode.class,
            TwinSearchConfigMode.TwinSearchHead2TwinSearchMode.class
    })
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;

    @Override
    public void map(TwinSearchEntity src, TwinSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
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
        if (mapperContext.hasModeButNot(PermissionMode.TwinSearch2PermissionMode.HIDE) && src.getPermissionId() != null) {
            twinSearchConfigService.loadPermission(src);
            permissionRestDTOMapper.postpone(src.getPermission(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(PermissionMode.TwinSearch2PermissionMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinSearchAliasMode.TwinSearch2TwinSearchAliasMode.HIDE) && src.getTwinSearchAliasId() != null) {
            twinSearchConfigService.loadTwinSearchAlias(src);
            twinSearchAliasRestDTOMapper.postpone(src.getTwinSearchAlias(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinSearchAliasMode.TwinSearch2TwinSearchAliasMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinSearchConfigMode.TwinSearchHead2TwinSearchMode.HIDE) && src.getHeadTwinSearchId() != null) {
            twinSearchConfigService.loadHeadTwinSearch(src);
            twinSearchConfigRestDTOMapper.postpone(src.getHeadTwinSearch(), mapperContext.forkOnPoint(TwinSearchConfigMode.TwinSearchHead2TwinSearchMode.SHORT));
        }
    }
}
