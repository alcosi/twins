package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001Entity;
import org.twins.face.domain.navbar.nb001.FaceNB001BreadcrumbsConfig;
import org.twins.face.domain.navbar.nb001.FaceNB001Config;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001DTOv1;
import org.twins.face.service.navbar.FaceNB001Service;

import java.util.Collection;
import java.util.List;


/**
 * Maps an NB001 navbar variant resolved for the request — a {@link FaceNB001Config}, assembled per request by
 * {@code FaceNB001Service.getConfig}: the navbar row with its menu tree and, when the request carries a current
 * twin, the breadcrumbs variant with its items and the active menu item. The DTO is a rendering DTO: it carries
 * what the client renders, nothing of the config management (the validator rules belong to the admin DTOs). The
 * config is rendered the same way on every request; the only show mode here decides whether the area icons are
 * added as related objects. Nothing request-dependent is evaluated here; the only loads are the entity relations
 * the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigNB001Mapper extends FaceConfigMapper<FaceNB001Config, FaceNB001Entity, FaceNB001DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceConfigNB001MenuItemMapper faceConfigNB001MenuItemMapper;
    protected final FaceConfigNB001BreadcrumbsItemMapper faceConfigNB001BreadcrumbsItemMapper;
    protected final FaceNB001Service faceNB001Service;
    private final ResourceService resourceService;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceNB001Config src, FaceNB001DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceNB001Entity config = src.getConfig();
        faceNB001Service.loadFaces(config);
        faceNB001Service.loadIconResources(config); // the deprecated icon urls are always rendered
        faceRestDTOMapper.map(config.getFace(), dst, faceContext(mapperContext));
        dst
                .setAdminAreaLabel(I18nCacheHolder.addId(config.getAdminAreaLabelI18nId()))
                .setAdminAreaIcon(resourceService.getResourceUri(config.getAdminAreaIconResource())) // deprecated url kept for FE compatibility
                .setUserAreaLabel(I18nCacheHolder.addId(config.getUserAreaLabelI18nId()))
                .setUserAreaIcon(resourceService.getResourceUri(config.getUserAreaIconResource())) // deprecated url kept for FE compatibility
                .setAdminAreaIconResourceId(config.getAdminAreaIconResourceId())
                .setUserAreaIconResourceId(config.getUserAreaIconResourceId())
                .setUserAreaMenuItems(faceConfigNB001MenuItemMapper.convertCollection(src.getMenuItems(), mapperContext));
        FaceNB001BreadcrumbsConfig breadcrumbs = src.getBreadcrumbs();
        if (breadcrumbs != null) {
            dst
                    .setBreadcrumbs(faceConfigNB001BreadcrumbsItemMapper.convertCollection(breadcrumbs.getItems(), mapperContext))
                    .setActiveMenuItemId(breadcrumbs.getConfig().getActiveFaceNB001MenuItemId());
        }
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            // icon resources are already loaded above (the deprecated icon urls are always rendered)
            resourceRestDTOMapper.postpone(config.getAdminAreaIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            resourceRestDTOMapper.postpone(config.getUserAreaIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        List<FaceNB001Entity> entities = configs(srcCollection);
        faceNB001Service.loadFaces(entities);
        faceNB001Service.loadIconResources(entities); // the deprecated icon urls are always rendered
    }
}
