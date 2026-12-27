package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.permission.PermissionRestDTOMapper;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001MenuItemEntity;
import org.twins.face.domain.navbar.nb001.FaceNB001MenuItemConfig;
import org.twins.face.dto.rest.navbar.nb001.FaceConfigNB001MenuItemDTOv1;
import org.twins.face.service.navbar.FaceNB001MenuItemService;

import java.util.Collection;
import java.util.List;


/**
 * Maps an NB001 menu item resolved for the request — a {@link FaceNB001MenuItemConfig}, assembled per request by
 * {@code FaceNB001MenuItemService.getMenuItemConfigs}: the item row with its nested items and its counter badge.
 * The DTO is a rendering DTO: it carries what the client renders, nothing of the config management. The config is
 * rendered the same way on every request; the show modes only decide which related objects are added (the target
 * twin, the permission, the icon). Nothing request-dependent is evaluated here. The nested items arrive already
 * resolved for the twin (valid rows, sorted, with their counters); they are nested into the item DTO by a
 * recursive {@code convertCollection} through THIS mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigNB001MenuItemMapper extends FaceConfigMapper<FaceNB001MenuItemConfig, FaceConfigNB001MenuItemDTOv1, FaceNB001MenuItemEntity> {
    private final FaceNB001MenuItemService faceNB001MenuItemService;
    private final ResourceService resourceService;

    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001MenuItem2PermissionMode.class)
    private final PermissionRestDTOMapper permissionRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001MenuItem2TwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;

    @Override
    public void map(FaceNB001MenuItemConfig src, FaceConfigNB001MenuItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceNB001MenuItemEntity item = src.getConfigEntity();
        faceNB001MenuItemService.loadIconResources(item); // the deprecated icon url is always rendered
        dst
                .setId(item.getId())
                .setLabel(I18nCacheHolder.addId(item.getLabelI18nId()))
                .setDescription(I18nCacheHolder.addId(item.getDescriptionI18nId()))
                .setIcon(resourceService.getResourceUri(item.getIconResource())) // deprecated url kept for FE compatibility
                .setDisabled(item.getStatus() == FaceNB001MenuItemEntity.Status.DISABLED) //todo
                .setTargetTwinId(item.getTargetTwinId())
                .setGuardedByPermissionId(item.getPermissionId())
                .setParentFaceMenuItemId(item.getParentFaceMenuItemId())
                .setOrder(item.getOrder())
                .setCounterTwinSearchId(item.getCounterTwinSearchId())
                .setCounterTwinSearchParams(item.getCounterTwinSearchParams())
                .setFaceNB001Id(item.getFaceNB001Id())
                .setIconResourceId(item.getIconResourceId())
                // the badge is sent only when positive
                .setCounter(src.getCounter() != null && src.getCounter() > 0 ? src.getCounter() : null)
                .setChildren(convertCollection(src.getChildren(), mapperContext));

        // the twin DTO carries mainAlias - FE builds the navigation link from it (SHORT by default)
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2TwinMode.HIDE)) {
            faceNB001MenuItemService.loadTargetTwins(item);
            twinRestDTOMapper.postpone(item.getTargetTwin(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001MenuItem2TwinMode.SHORT));
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2PermissionMode.HIDE)) {
            faceNB001MenuItemService.loadPermissions(item);
            permissionRestDTOMapper.postpone(item.getPermission(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001MenuItem2PermissionMode.SHORT));
        }
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            // icon resources are already loaded above (the deprecated icon url is always rendered)
            resourceRestDTOMapper.postpone(item.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001MenuItemConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        List<FaceNB001MenuItemEntity> items = configs(srcCollection);
        faceNB001MenuItemService.loadIconResources(items); // the deprecated icon url is always rendered
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2TwinMode.HIDE)) {
            faceNB001MenuItemService.loadTargetTwins(items);
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2PermissionMode.HIDE)) {
            faceNB001MenuItemService.loadPermissions(items);
        }
    }
}
