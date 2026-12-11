package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.twinstatus.TwinStatusGroupDTOv1;
import org.twins.core.enums.sort.TwinStatusGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassMode;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.service.twinstatus.TwinStatusService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class TwinStatusGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinStatusEntity, TwinStatusGroupField>, TwinStatusGroupDTOv1> {
    @MapperModePointerBinding(modes = TwinClassMode.TwinStatus2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;

    private final TwinStatusService twinStatusService;

    @Override
    public void map(GroupResult<TwinStatusEntity, TwinStatusGroupField> src, TwinStatusGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst
                .setTwinClassId(entity.getTwinClassId())
                .setInheritable(entity.getInheritable())
                .setType(entity.getType())
                .setCount(src.getCount());

        if (needLoad(mapperContext, TwinClassMode.TwinStatus2TwinClassMode.HIDE, src, TwinStatusGroupField.twinClassId)) {
            twinStatusService.loadClass(entity);
            twinClassRestDTOMapper.postpone(entity.getTwinClass(), mapperContext.forkOnPoint(TwinClassMode.TwinStatus2TwinClassMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<TwinStatusEntity, TwinStatusGroupField>> srcCollection, MapperContext mapperContext) throws Exception {
        var entities = srcCollection.stream().map(GroupResult::getEntity).toList();
        var someCount = srcCollection.iterator().next();
        if (needLoad(mapperContext, TwinClassMode.TwinStatus2TwinClassMode.HIDE, someCount, TwinStatusGroupField.twinClassId)) {
            twinStatusService.loadClass(entities);
        }
    }
}
