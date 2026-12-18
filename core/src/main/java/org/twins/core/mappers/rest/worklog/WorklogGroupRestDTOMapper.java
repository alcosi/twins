package org.twins.core.mappers.rest.worklog;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.worklog.WorklogGroupDTOv1;
import org.twins.core.enums.sort.WorklogGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserMode;
import org.twins.core.mappers.rest.mappercontext.modes.WorklogMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.worklog.WorklogService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {WorklogMode.class})
public class WorklogGroupRestDTOMapper extends RestSimpleDTOMapper<
        GroupResult<WorklogEntity, WorklogGroupField>, WorklogGroupDTOv1> {

    @MapperModePointerBinding(modes = UserMode.Worklog2UserMode.class)
    private final UserRestDTOMapper userRestDTOMapper;

    @MapperModePointerBinding(modes = TwinMode.Worklog2TwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;

    private final WorklogService worklogService;

    @Override
    public void map(GroupResult<WorklogEntity, WorklogGroupField> src, WorklogGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        WorklogEntity entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst
                .setTwinId(entity.getTwinId())
                .setUserId(entity.getUserId())
                .setAuthorUserId(entity.getAuthorUserId())
                .setCount(src.getCount());

        boolean needUser = needLoad(mapperContext, UserMode.Worklog2UserMode.HIDE, src, WorklogGroupField.userId);
        boolean needAuthor = needLoad(mapperContext, UserMode.Worklog2UserMode.HIDE, src, WorklogGroupField.authorUserId);
        // both relations live on UserService — one batched load even when only one group field is requested
        if (needUser || needAuthor)
            worklogService.loadUsers(entity);
        if (needUser)
            userRestDTOMapper.postpone(entity.getUser(), mapperContext.forkOnPoint(UserMode.Worklog2UserMode.SHORT));
        if (needAuthor)
            userRestDTOMapper.postpone(entity.getAuthorUser(), mapperContext.forkOnPoint(UserMode.Worklog2UserMode.SHORT));
        if (needLoad(mapperContext, TwinMode.Worklog2TwinMode.HIDE, src, WorklogGroupField.twinId)) {
            worklogService.loadTwin(entity);
            twinRestDTOMapper.postpone(entity.getTwin(), mapperContext.forkOnPoint(TwinMode.Worklog2TwinMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<WorklogEntity, WorklogGroupField>> srcCollection, MapperContext mapperContext) throws Exception {
        var entities = srcCollection.stream().map(GroupResult::getEntity).toList();
        var someGroup = srcCollection.iterator().next();
        if (needLoad(mapperContext, UserMode.Worklog2UserMode.HIDE, someGroup, WorklogGroupField.userId)
                || needLoad(mapperContext, UserMode.Worklog2UserMode.HIDE, someGroup, WorklogGroupField.authorUserId))
            worklogService.loadUsers(entities);
        if (needLoad(mapperContext, TwinMode.Worklog2TwinMode.HIDE, someGroup, WorklogGroupField.twinId))
            worklogService.loadTwin(entities);
    }
}
