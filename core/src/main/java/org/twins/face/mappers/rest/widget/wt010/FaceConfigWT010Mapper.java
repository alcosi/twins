package org.twins.face.mappers.rest.widget.wt010;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.domain.face.FaceConfigRootPointed;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.widget.wt010.FaceWT010Entity;
import org.twins.face.dto.rest.widget.wt010.FaceWT010DTOv1;
import org.twins.face.service.widget.FaceWT010Service;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceConfigWT010Mapper extends FaceConfigMapper<FaceConfigRootPointed<FaceWT010Entity>, FaceWT010DTOv1, FaceWT010Entity> {

    private final FaceConfigRootPointedRestDTOMapper<FaceWT010Entity> faceWidgetRestDTOMapper;
    private final FaceWT010Service faceWT010Service;
    private final ResourceService resourceService;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceConfigRootPointed<FaceWT010Entity> src, FaceWT010DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        faceWT010Service.loadIconResources(src.getConfigEntity()); // the deprecated icon url is always rendered

        dst
                .setLabel(I18nCacheHolder.addId(src.getConfigEntity().getLabelId()))
                .setClassSelectorLabel(I18nCacheHolder.addId(src.getConfigEntity().getClassSelectorLabelI18nId()))
                .setSaveChangesLabel(I18nCacheHolder.addId(src.getConfigEntity().getSaveChangesLabelI18nId()))
                .setTwinClassSearchId(src.getConfigEntity().getTwinClassSearchId())
                .setIconUrl(resourceService.getResourceUri(src.getConfigEntity().getIconResource())) // deprecated url kept for FE compatibility
                .setIconResourceId(src.getConfigEntity().getIconResourceId());
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            // icon resources are already loaded above (the deprecated icon url is always rendered)
            resourceRestDTOMapper.postpone(src.getConfigEntity().getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceConfigRootPointed<FaceWT010Entity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT010Service.loadIconResources(configs(srcCollection)); // the deprecated icon url is always rendered
    }
}
