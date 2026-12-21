package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.permission.PermissionRestDTOMapper;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.service.face.FaceCounterBadgeService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001MenuItemEntity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001MenuItemDTOv1;
import org.twins.face.service.navbar.FaceNB001MenuItemService;

import java.util.Collection;
import java.util.List;


@Component
@RequiredArgsConstructor
public class FaceNB001MenuItemRestDTOMapper extends RestSimpleDTOMapper<FaceNB001MenuItemEntity, FaceNB001MenuItemDTOv1> {
    private final ResourceService resourceService;
    private final FaceNB001MenuItemService faceNB001MenuItemService;
    private final FaceCounterBadgeService faceCounterBadgeService;

    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001MenuItem2PermissionMode.class)
    private final PermissionRestDTOMapper permissionRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001MenuItem2TwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;

    @Override
    public void map(FaceNB001MenuItemEntity src, FaceNB001MenuItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceNB001MenuItemService.loadChildren(src);
        faceNB001MenuItemService.loadIconResources(src);
        faceCounterBadgeService.loadCounters(src);
        //endless looping is impossible: parent cycles are rejected by face_nb001_menu_item_compute_tree_trigger (V1.4.397.05)
        List<FaceNB001MenuItemDTOv1> children = src.getChildren() == null ? null
                : convertCollection(faceNB001MenuItemService.filterVariantsSorted(src.getChildren()), mapperContext);
        faceCounterBadgeService.aggregateCounter(src); // after children counters are filled
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId()))
                .setDescription(I18nCacheHolder.addId(src.getDescriptionI18nId()))
                .setDisabled(src.getStatus() == FaceNB001MenuItemEntity.Status.DISABLED) //todo
                .setIcon(resourceService.getResourceUri(src.getIconResource()))
                .setTargetTwinId(src.getTargetTwinId())
                .setGuardedByPermissionId(src.getPermissionId())
                .setParentFaceMenuItemId(src.getParentFaceMenuItemId())
                .setOrder(src.getOrder())
                .setCounterTwinSearchId(src.getCounterTwinSearchId())
                .setCounterAggregate(Boolean.TRUE.equals(src.getCounterAggregate()))
                .setCounter(src.getCounter() != null && src.getCounter() > 0 ? src.getCounter() : null)
                .setChildren(children);

        // the twin DTO carries mainAlias - FE builds the navigation link from it (SHORT by default)
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2TwinMode.HIDE)) {
            faceNB001MenuItemService.loadTargetTwins(src);
            twinRestDTOMapper.postpone(src.getTargetTwin(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001MenuItem2TwinMode.SHORT));
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2PermissionMode.HIDE)) {
            faceNB001MenuItemService.loadPermissions(src);
            permissionRestDTOMapper.postpone(src.getPermission(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001MenuItem2PermissionMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceNB001Id(src.getFaceNB001Id())
                    .setIconResourceId(src.getIconResourceId());
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources are already loaded above (icon url is mapped in every mode)
                resourceRestDTOMapper.postpone(src.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001MenuItemEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001MenuItemService.loadChildren(srcCollection);
        faceNB001MenuItemService.loadIconResources(srcCollection);
        faceCounterBadgeService.loadCounters(srcCollection);
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2TwinMode.HIDE)) {
            faceNB001MenuItemService.loadTargetTwins(srcCollection);
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItem2PermissionMode.HIDE)) {
            faceNB001MenuItemService.loadPermissions(srcCollection);
        }
    }
}
