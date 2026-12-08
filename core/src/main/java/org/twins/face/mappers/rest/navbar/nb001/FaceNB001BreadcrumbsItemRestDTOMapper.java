package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerRestDTOMapper;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsItemEntity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001BreadcrumbsItemDTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsItemService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsItemRestDTOMapper extends RestSimpleDTOMapper<FaceNB001BreadcrumbsItemEntity, FaceNB001BreadcrumbsItemDTOv1> {
    private final ResourceService resourceService;
    private final FaceService faceService;
    private final FaceTwinPointerService faceTwinPointerService;
    private final FaceNB001BreadcrumbsItemService faceNB001BreadcrumbsItemService;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceNB001BreadcrumbsItemEntity src, FaceNB001BreadcrumbsItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceNB001BreadcrumbsItemService.loadIconResources(src);
        TwinEntity twin = faceService.getRequestFacePointers().getCurrentTwin() == null
                ? null
                : faceTwinPointerService.getPointer(src.getTargetTwinPointerId());

        dst
                .setId(src.getId())
                .setOrder(src.getOrder())
                .setTwinId(twin != null ? twin.getId() : null)
                .setLabel(I18nCacheHolder.addId(src.getLabelId()))
                .setIconUrl(resourceService.getResourceUri(src.getIconResource()));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceNB001BreadcrumbsId(src.getFaceNB001BreadcrumbsId())
                    .setTargetTwinPointerId(src.getTargetTwinPointerId())
                    .setIconResourceId(src.getIconResourceId());
            if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.HIDE)) {
                faceNB001BreadcrumbsItemService.loadTargetTwinPointers(src);
                twinPointerRestDTOMapper.postpone(src.getTargetTwinPointer(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.SHORT));
            }
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources are already loaded above (icon url is mapped in every mode)
                resourceRestDTOMapper.postpone(src.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001BreadcrumbsItemEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001BreadcrumbsItemService.loadIconResources(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.HIDE))
            faceNB001BreadcrumbsItemService.loadTargetTwinPointers(srcCollection);
    }
}
