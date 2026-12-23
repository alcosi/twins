package org.twins.face.mappers.rest.tc.tc001;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.tc.tc001.FaceTC001Entity;
import org.twins.face.domain.tc.tc001.FaceTC001Config;
import org.twins.face.dto.rest.tc.tc001.FaceTC001DTOv1;
import org.twins.face.service.tc.FaceTC001Service;

import java.util.Collection;
import java.util.List;


/**
 * Maps a TC001 twin-create widget variant resolved for the request — a {@link FaceTC001Config}, assembled per
 * request by {@code FaceTC001Service.getConfig}: the config row with its option rows, each with its head twin
 * resolved. The DTO is a rendering DTO: it carries what the client renders, nothing of the config management (the
 * validator rules belong to the admin DTOs). The config is rendered the same way on every request; the only show
 * mode here decides whether the header icon is added as a related object. Nothing request-dependent is evaluated
 * here.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigTC001Mapper extends FaceConfigMapper<FaceTC001Config, FaceTC001Entity, FaceTC001DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceConfigTC001OptionMapper faceConfigTC001OptionMapper;
    private final ResourceService resourceService;
    private final FaceTC001Service faceTC001Service;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceTC001Config src, FaceTC001DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceTC001Entity config = src.getConfig();
        faceTC001Service.loadFace(config);
        faceTC001Service.loadIconResources(config);
        faceRestDTOMapper.map(config.getFace(), dst, faceContext(mapperContext));
        dst
                .setKey(config.getKey())
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "))
                .setSaveButtonLabel(I18nCacheHolder.addId(config.getSaveButtonLabelI18nId()))
                .setHeaderLabel(I18nCacheHolder.addId(config.getHeaderI18nId()))
                .setOptionSelectLabel(I18nCacheHolder.addId(config.getOptionSelectI18nId()))
                .setSketchMode(config.getSketchMode())
                .setSingleOptionSilentMode(config.getSingleOptionSilentMode())
                .setIcon(resourceService.getResourceUri(config.getIconResource())) // deprecated url kept for FE compatibility
                .setIconResourceId(config.getIconResourceId())
                .setOptions(faceConfigTC001OptionMapper.convertCollection(src.getOptions(), mapperContext));
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            faceTC001Service.loadIconResources(config);
            resourceRestDTOMapper.postpone(config.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceTC001Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        List<FaceTC001Entity> entities = configs(srcCollection);
        faceTC001Service.loadFace(entities);
        faceTC001Service.loadIconResources(entities);
    }
}
