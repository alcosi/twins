package org.twins.face.mappers.rest.widget.wt003;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.widget.wt003.FaceWT003Entity;
import org.twins.face.domain.widget.wt003.FaceWT003Config;
import org.twins.face.dto.rest.widget.wt003.FaceWT003DTOv1;
import org.twins.face.service.widget.FaceWT003Service;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceConfigWT003Mapper extends FaceConfigMapper<FaceWT003Config, FaceWT003DTOv1, FaceWT003Entity> {

    protected final FaceConfigRootPointedRestDTOMapper<FaceWT003Entity> faceWidgetRestDTOMapper;
    private final FaceWT003Service faceWT003Service;
    private final ResourceService resourceService;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;
    @MapperModePointerBinding(modes = {FaceWT003Modes.FaceWT0032TitleSubstitutionTwinClassFieldMode.class, FaceWT003Modes.FaceWT0032MessageSubstitutionTwinClassFieldMode.class})
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;

    @Override
    public void map(FaceWT003Config src, FaceWT003DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT003Entity config = src.getConfigEntity();
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        faceWT003Service.loadIconResources(config); // the deprecated icon url is always rendered

        // the localized strings (with the substitution contexts) are resolved for the whole response in one batch
        dst
                .setLevel(config.getLevel())
                .setTitle(I18nCacheHolder.addId(config.getTitleI18nId(), src.getTitleContext()))
                .setMessage(I18nCacheHolder.addId(config.getMessageI18nId(), src.getMessageContext()))
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "))
                .setIcon(resourceService.getResourceUri(config.getIconResource())) // deprecated url kept for FE compatibility
                .setIconResourceId(config.getIconResourceId())
                .setTitleSubstitutionTwinClassFieldId(config.getTitleSubstitutionTwinClassFieldId())
                .setMessageSubstitutionTwinClassFieldId(config.getMessageSubstitutionTwinClassFieldId());
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            // icon resources are already loaded above (the deprecated icon url is always rendered)
            resourceRestDTOMapper.postpone(config.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
        // the substitution fields are already loaded by the config assembly (the translation is always rendered)
        if (mapperContext.hasModeButNot(FaceWT003Modes.FaceWT0032TitleSubstitutionTwinClassFieldMode.HIDE))
            twinClassFieldRestDTOMapper.postpone(config.getSubstitutionTitleField(), mapperContext.forkOnPoint(FaceWT003Modes.FaceWT0032TitleSubstitutionTwinClassFieldMode.SHORT));
        if (mapperContext.hasModeButNot(FaceWT003Modes.FaceWT0032MessageSubstitutionTwinClassFieldMode.HIDE))
            twinClassFieldRestDTOMapper.postpone(config.getSubstitutionMessageField(), mapperContext.forkOnPoint(FaceWT003Modes.FaceWT0032MessageSubstitutionTwinClassFieldMode.SHORT));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT003Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
        faceWT003Service.loadIconResources(configs(srcCollection)); // the deprecated icon url is always rendered
    }
}
