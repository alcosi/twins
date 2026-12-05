package org.twins.core.mappers.rest.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.storage.StorageGroupDTOv1;
import org.twins.core.enums.sort.StorageGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class StorageGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<StorageEntity, StorageGroupField>, StorageGroupDTOv1> {

    @MapperModePointerBinding(modes = FeaturerMode.Storage2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(GroupResult<StorageEntity, StorageGroupField> src, StorageGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst
                .setStoragerFeaturerId(entity.getStoragerFeaturerId())
                .setCount(src.getCount());
        // group rows carry no storager params (not selected by the group query) — featurer id is enough here
        if (needLoad(mapperContext, FeaturerMode.Storage2FeaturerMode.HIDE, src, StorageGroupField.storagerFeaturerId)) {
            featurerParametrizedRestDTOMapper.postpone(entity.getStoragerFeaturerId(), null,
                    mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.Storage2FeaturerMode.SHORT)));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<StorageEntity, StorageGroupField>> srcCollection, MapperContext mapperContext) throws Exception {
        // featurer postponing needs no batch preloading: ids are already on the group rows
    }
}
