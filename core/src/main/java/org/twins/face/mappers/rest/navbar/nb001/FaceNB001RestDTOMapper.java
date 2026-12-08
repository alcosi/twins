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
import org.twins.core.service.face.FaceService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsEntity;
import org.twins.face.dao.navbar.nb001.FaceNB001Entity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001DTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsItemService;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsService;
import org.twins.face.service.navbar.FaceNB001MenuItemService;
import org.twins.face.service.navbar.FaceNB001Service;

import java.util.Collection;


@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {
        FaceNB001Modes.FaceNB001MenuItemCollectionMode.class,
        FaceNB001Modes.FaceNB001BreadcrumbsCollectionMode.class
})
public class FaceNB001RestDTOMapper extends RestSimpleDTOMapper<FaceNB001Entity, FaceNB001DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceNB001MenuItemRestDTOMapper faceNB001MenuItemRestDTOMapper;
    protected final FaceNB001BreadcrumbsItemRestDTOMapper faceNB001BreadcrumbsItemRestDTOMapper;
    protected final FaceNB001Service faceNB001Service;
    protected final FaceNB001MenuItemService faceNB001MenuItemService;
    protected final FaceNB001BreadcrumbsService faceNB001BreadcrumbsService;
    protected final FaceNB001BreadcrumbsItemService faceNB001BreadcrumbsItemService;
    protected final FaceService faceService;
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
            // NOTE: breadcrumbs config variants (admin listing) intentionally NOT embedded here -
            // they will be served by a dedicated FaceNB001Breadcrumbs search API, as everywhere in core
        }
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItemCollectionMode.HIDE)) {
            faceNB001Service.loadMenuItems(src);
            var menuItems = faceNB001MenuItemService.filterVariantsSorted(src.getMenuItems());
            dst.setUserAreaMenuItems(faceNB001MenuItemRestDTOMapper.convertCollection(menuItems, mapperContext));
        }
        // breadcrumbs resolve only with a twin context (see FaceNB001DTOv1): without twinId no
        // breadcrumbs block is mapped at all, and rule-based variants are treated as unsuitable
        // (fail-closed, see FaceTwinPointerValidatorRuleService.isValid)
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsCollectionMode.HIDE)
                && faceService.getRequestFacePointers().getCurrentTwin() != null) {
            faceNB001Service.loadBreadcrumbs(src);
            FaceNB001BreadcrumbsEntity breadcrumbs = faceNB001BreadcrumbsService.findSingleVariantOrNull(src.getBreadcrumbs().getCollection());
            if (breadcrumbs != null) {
                faceNB001BreadcrumbsService.loadBreadcrumbsItems(breadcrumbs);
                var breadCrumbsItems = faceNB001BreadcrumbsItemService.filterVariantsSorted(breadcrumbs.getItems());
                dst
                        .setBreadcrumbs(faceNB001BreadcrumbsItemRestDTOMapper.convertCollection(breadCrumbsItems, mapperContext))
                        .setActiveMenuItemId(breadcrumbs.getActiveFaceNB001MenuItemId());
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
        if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001MenuItemCollectionMode.HIDE)) {
            faceNB001Service.loadMenuItems(srcCollection);
        }
    }
}
