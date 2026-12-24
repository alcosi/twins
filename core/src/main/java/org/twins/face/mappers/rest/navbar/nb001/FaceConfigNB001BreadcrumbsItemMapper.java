package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsItemEntity;
import org.twins.face.domain.navbar.nb001.FaceNB001BreadcrumbsItemConfig;
import org.twins.face.dto.rest.navbar.nb001.FaceConfigNB001BreadcrumbsItemDTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsItemService;

import java.util.Collection;



/**
 * Maps an NB001 breadcrumbs item resolved for the request — a {@link FaceNB001BreadcrumbsItemConfig}, assembled
 * per request by {@code FaceNB001BreadcrumbsItemService.getItemConfigs}: the item row with its target twin
 * resolved by the pointer and its label computed. The DTO is a rendering DTO: it carries what the client renders,
 * nothing of the config management (the target twin pointer and the stringifier configuration belong to the admin
 * DTOs). The config is rendered the same way on every request; the show modes only decide which related objects
 * are added (the target twin, the icon). Nothing request-dependent is evaluated here.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigNB001BreadcrumbsItemMapper extends FaceConfigMapper<FaceNB001BreadcrumbsItemConfig, FaceConfigNB001BreadcrumbsItemDTOv1, FaceNB001BreadcrumbsItemEntity> {
    private final FaceNB001BreadcrumbsItemService faceNB001BreadcrumbsItemService;
    private final ResourceService resourceService;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceNB001BreadcrumbsItemConfig src, FaceConfigNB001BreadcrumbsItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceNB001BreadcrumbsItemEntity item = src.getConfigEntity();
        faceNB001BreadcrumbsItemService.loadIconResources(item); // the deprecated icon url is always rendered
        dst
                .setId(item.getId())
                .setOrder(item.getOrder())
                .setTargetTwinId(src.getTargetTwin() != null ? src.getTargetTwin().getId() : null)
                .setLabel(src.getLabel())
                .setIconUrl(resourceService.getResourceUri(item.getIconResource())) // deprecated url kept for FE compatibility
                .setFaceNB001BreadcrumbsId(item.getFaceNB001BreadcrumbsId())
                .setIconResourceId(item.getIconResourceId());
        // the twin DTO carries mainAlias - FE builds the link from it (SHORT by default); the twin is already
        // resolved by the config assembly, no extra loading
        if (src.getTargetTwin() != null && mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode.HIDE)) {
            twinRestDTOMapper.postpone(src.getTargetTwin(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode.SHORT));
        }
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            // icon resources are already loaded above (the deprecated icon url is always rendered)
            resourceRestDTOMapper.postpone(item.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001BreadcrumbsItemConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001BreadcrumbsItemService.loadIconResources(configs(srcCollection)); // the deprecated icon url is always rendered
    }
}
