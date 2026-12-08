package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.data.util.Pair;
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
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsItemEntity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001BreadcrumbsItemDTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsItemService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsItemRestDTOMapper extends RestSimpleDTOMapper<Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity>, FaceNB001BreadcrumbsItemDTOv1> {
    private final ResourceService resourceService;
    private final FaceNB001BreadcrumbsItemService faceNB001BreadcrumbsItemService;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity> src, FaceNB001BreadcrumbsItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        TwinEntity twin = src.getSecond();
        FaceNB001BreadcrumbsItemEntity item = src.getFirst();
        faceNB001BreadcrumbsItemService.loadIconResources(item);

        dst
                .setId(item.getId())
                .setOrder(item.getOrder())
                // twin is null when the items are mapped as a plain config without twin resolution:
                // twin pointers resolve against the current twin and there may be none
                .setTwinId(twin != null ? twin.getId() : null)
                .setLabel(I18nCacheHolder.addId(item.getLabelId()))
                .setIconUrl(resourceService.getResourceUri(item.getIconResource()));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceNB001BreadcrumbsId(item.getFaceNB001BreadcrumbsId())
                    .setTwinPointerId(item.getTwinPointerId())
                    .setIconResourceId(item.getIconResourceId());
            if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.HIDE)) {
                faceNB001BreadcrumbsItemService.loadTwinPointers(item);
                twinPointerRestDTOMapper.postpone(item.getTwinPointer(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.SHORT));
            }
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources are already loaded above (icon url is mapped in every mode)
                resourceRestDTOMapper.postpone(item.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001BreadcrumbsItemService.loadIconResources(srcCollection.stream().map(Pair::getFirst).toList());
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.HIDE))
            faceNB001BreadcrumbsItemService.loadTwinPointers(srcCollection.stream().map(Pair::getFirst).toList());
    }
}
