package org.twins.face.mappers.rest.widget.wt002;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.widget.wt002.FaceWT002ButtonEntity;
import org.twins.face.dto.rest.widget.wt002.FaceConfigWT002ButtonDTOv1;
import org.twins.face.service.widget.FaceWT002ButtonService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceConfigWT002ButtonMapper extends RestSimpleDTOMapper<FaceWT002ButtonEntity, FaceConfigWT002ButtonDTOv1> {
    private final FaceWT002ButtonService faceWT002ButtonService;
    private final ResourceService resourceService;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;
    @MapperModePointerBinding(modes = FaceMode.ModalFace2FaceMode.class)
    protected final FaceRestDTOMapper faceRestDTOMapper;

    @Override
    public void map(FaceWT002ButtonEntity src, FaceConfigWT002ButtonDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT002ButtonService.loadIconResources(src); // the deprecated icon url is always rendered
        dst
                .setId(src.getId())
                .setKey(src.getKey())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId()))
                .setStyleClasses(StringUtils.splitToSet(src.getStyleClasses(), " "))
                .setIcon(resourceService.getResourceUri(src.getIconResource())) // deprecated url kept for FE compatibility
                .setFaceWT002Id(src.getFaceWT002Id())
                .setIconResourceId(src.getIconResourceId());

        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT002ButtonService.loadModalFaces(src);
            faceRestDTOMapper.postpone(src.getModalFace(), mapperContext.forkOnPoint(FaceMode.ModalFace2FaceMode.SHORT));
            dst.setModalFaceId(src.getModalFaceId());
        }
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            // icon resources are already loaded above (the deprecated icon url is always rendered)
            resourceRestDTOMapper.postpone(src.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT002ButtonEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT002ButtonService.loadIconResources(srcCollection); // the deprecated icon url is always rendered
        if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
            faceWT002ButtonService.loadModalFaces(srcCollection);
        }
    }
}
