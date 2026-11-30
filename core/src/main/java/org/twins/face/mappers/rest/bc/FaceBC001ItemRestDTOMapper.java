package org.twins.face.mappers.rest.bc;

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
import org.twins.face.dao.bc.FaceBC001ItemEntity;
import org.twins.face.dto.rest.bc.FaceBC001ItemDTOv1;
import org.twins.face.service.bc.FaceBC001Service;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceBC001ItemRestDTOMapper extends RestSimpleDTOMapper<Pair<FaceBC001ItemEntity, TwinEntity>, FaceBC001ItemDTOv1> {
    private final ResourceService resourceService;
    private final FaceBC001Service faceBC001Service;
    @MapperModePointerBinding(modes = FaceBC001Modes.FaceBC001Item2TwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(Pair<FaceBC001ItemEntity, TwinEntity> src, FaceBC001ItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        TwinEntity twin = src.getSecond();
        FaceBC001ItemEntity item = src.getFirst();
        faceBC001Service.loadIconResources(item);

        dst
                .setId(item.getId())
                .setOrder(item.getOrder())
                .setTwinId(twin.getId())
                .setLabel(I18nCacheHolder.addId(item.getLabelId()))
                .setIconUrl(resourceService.getResourceUri(item.getIconResource()));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceBC001Id(item.getFaceBC001Id())
                    .setTwinPointerId(item.getTwinPointerId())
                    .setIconResourceId(item.getIconResourceId());
            if (mapperContext.hasModeButNot(FaceBC001Modes.FaceBC001Item2TwinPointerMode.HIDE)) {
                faceBC001Service.loadItemTwinPointers(item);
                twinPointerRestDTOMapper.postpone(item.getTwinPointer(), mapperContext.forkOnPoint(FaceBC001Modes.FaceBC001Item2TwinPointerMode.SHORT));
            }
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources are already loaded above (icon url is mapped in every mode)
                resourceRestDTOMapper.postpone(item.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<Pair<FaceBC001ItemEntity, TwinEntity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceBC001Service.loadIconResources(srcCollection.stream().map(Pair::getFirst).toList());
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(FaceBC001Modes.FaceBC001Item2TwinPointerMode.HIDE))
            faceBC001Service.loadItemTwinPointers(srcCollection.stream().map(Pair::getFirst).toList());
    }
}
