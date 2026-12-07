package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001Entity;
import org.twins.face.dao.navbar.nb001.FaceNB001MenuItemEntity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001DTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsService;
import org.twins.face.service.navbar.FaceNB001MenuItemService;
import org.twins.face.service.navbar.FaceNB001Service;

import java.util.Collection;
import java.util.List;


@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {
        FaceNB001Modes.FaceNB001MenuItemCollectionMode.class,
        FaceNB001Modes.FaceNB001BreadcrumbsCollectionMode.class
})
public class FaceNB001RestDTOMapper extends RestSimpleDTOMapper<FaceNB001Entity, FaceNB001DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceNB001MenuItemRestDTOMapper faceNB001MenuItemRestDTOMapper;
    protected final FaceNB001BreadcrumbsRestDTOMapper faceNB001BreadcrumbsRestDTOMapper;
    protected final FaceNB001BreadcrumbsItemRestDTOMapper faceNB001BreadcrumbsItemRestDTOMapper;
    protected final FaceNB001Service faceNB001Service;
    protected final FaceNB001MenuItemService faceNB001MenuItemService;
    protected final FaceNB001BreadcrumbsService faceNB001BreadcrumbsService;
    private final ResourceService resourceService;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceNB001Entity src, FaceNB001DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceNB001Service.loadFaces(src);
        faceRestDTOMapper.map(src.getFace(), dst, mapperContext);
        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) { // perhaps we need some separate mode
            case DETAILED, MANAGED -> {
                faceNB001Service.loadIconResources(src);
                dst
                        .setAdminAreaLabel(I18nCacheHolder.addId(src.getAdminAreaLabelI18nId()))
                        .setAdminAreaIcon(resourceService.getResourceUri(src.getAdminAreaIconResource()))
                        .setUserAreaLabel(I18nCacheHolder.addId(src.getUserAreaLabelI18nId()))
                        .setUserAreaIcon(resourceService.getResourceUri(src.getUserAreaIconResource()));
            }
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setAdminAreaIconResourceId(src.getAdminAreaIconResourceId())
                    .setUserAreaIconResourceId(src.getUserAreaIconResourceId());
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources are already loaded above (icon urls are mapped in DETAILED/MANAGED)
                resourceRestDTOMapper.postpone(src.getAdminAreaIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
                resourceRestDTOMapper.postpone(src.getUserAreaIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
            faceNB001Service.loadBreadcrumbsVariants(src);
            dst.setBreadcrumbsVariants(faceNB001BreadcrumbsRestDTOMapper.convertCollection(src.getBreadcrumbsVariants().getCollection(), mapperContext));
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItemCollectionMode.HIDE)) {
            faceNB001Service.loadMenuItems(src);
            dst.setUserAreaMenuItems(faceNB001MenuItemRestDTOMapper.convertCollection(sortedMenuItems(src.getMenuItems()), mapperContext));
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsCollectionMode.HIDE)) {
            // resolves the variant for the current twin (null when the request has no twin context
            // or no variant applies) and maps the resolved trail
            faceNB001Service.loadBreadcrumbs(src);
            if (src.getBreadcrumbs() != null) {
                dst
                        .setBreadcrumbs(faceNB001BreadcrumbsItemRestDTOMapper.convertCollection(faceNB001BreadcrumbsService.getItemToTwinPairs(src.getBreadcrumbs()), mapperContext))
                        .setActiveMenuItemId(src.getBreadcrumbs().getActiveFaceNB001MenuItemId());
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001Entity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001Service.loadFaces(srcCollection);
        FaceMode faceMode = mapperContext.getModeOrUse(FaceMode.SHORT);
        if (faceMode == FaceMode.DETAILED || faceMode == FaceMode.MANAGED) {
            faceNB001Service.loadIconResources(srcCollection);
        }
        if (faceMode == FaceMode.MANAGED) {
            faceNB001Service.loadBreadcrumbsVariants(srcCollection);
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItemCollectionMode.HIDE)) {
            faceNB001Service.loadMenuItems(srcCollection);
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsCollectionMode.HIDE)) {
            faceNB001Service.loadBreadcrumbs(srcCollection);
        }
    }

    private List<FaceNB001MenuItemEntity> sortedMenuItems(Iterable<FaceNB001MenuItemEntity> items) {
        if (items == null)
            return null;
        return faceNB001MenuItemService.sorted(items);
    }
}
