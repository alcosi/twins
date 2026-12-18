package org.twins.core.mappers.rest.worklog;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dto.rest.worklog.WorklogDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserMode;
import org.twins.core.mappers.rest.mappercontext.modes.WorklogActionMode;
import org.twins.core.mappers.rest.mappercontext.modes.WorklogMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.worklog.WorklogActionService;
import org.twins.core.service.worklog.WorklogService;

import java.util.Collection;

import static org.cambium.common.util.DateUtils.convertOrNull;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {WorklogMode.class, WorklogActionMode.class})
public class WorklogRestDTOMapper extends RestSimpleDTOMapper<WorklogEntity, WorklogDTOv1> {

    @MapperModePointerBinding(modes = UserMode.Worklog2UserMode.class)
    private final UserRestDTOMapper userRestDTOMapper;

    @Lazy
    @Autowired
    @MapperModePointerBinding(modes = TwinMode.Worklog2TwinMode.class)
    private TwinRestDTOMapperV2 twinRestDTOMapper;

    private final WorklogService worklogService;
    private final WorklogActionService worklogActionService;

    @Override
    public void map(WorklogEntity src, WorklogDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(WorklogMode.SHORT)) {
            case SHORT ->
                dst
                        .setId(src.getId())
                        .setTwinId(src.getTwinId())
                        .setUserId(src.getUserId())
                        .setMinutesSpent(src.getMinutesSpent())
                        .setLoggedAt(src.getLoggedAt());
            case DETAILED ->
                dst
                        .setId(src.getId())
                        .setTwinId(src.getTwinId())
                        .setUserId(src.getUserId())
                        .setAuthorUserId(src.getAuthorUserId())
                        .setMinutesSpent(src.getMinutesSpent())
                        .setLoggedAt(src.getLoggedAt())
                        .setDescription(src.getDescription())
                        .setChangedAt(convertOrNull(src.getChangedAt()));
        }
        if (mapperContext.hasModeButNot(WorklogActionMode.HIDE)) {
            worklogActionService.loadWorklogActions(src);
            dst.setWorklogActions(src.getWorklogActions());
        }
        if (mapperContext.hasModeButNot(UserMode.Worklog2UserMode.HIDE)) {
            worklogService.loadUsers(src);
            dst.setUserId(src.getUserId());
            dst.setAuthorUserId(src.getAuthorUserId());
            userRestDTOMapper.postpone(src.getUser(),
                    mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Worklog2UserMode.SHORT)));
            userRestDTOMapper.postpone(src.getAuthorUser(),
                    mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Worklog2UserMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinMode.Worklog2TwinMode.HIDE)) {
            dst.setTwinId(src.getTwinId());
            worklogService.loadTwin(src);
            twinRestDTOMapper.postpone(src.getTwin(),
                    mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinMode.Worklog2TwinMode.SHORT)));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<WorklogEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.hasModeButNot(WorklogActionMode.HIDE))
            worklogActionService.loadWorklogActions(srcCollection);
        if (mapperContext.hasModeButNot(UserMode.Worklog2UserMode.HIDE)) {
            worklogService.loadUsers(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinMode.Worklog2TwinMode.HIDE))
            worklogService.loadTwin(srcCollection);
    }

    @Override
    public boolean hideMode(MapperContext mapperContext) {
        return mapperContext.hasModeOrEmpty(WorklogMode.HIDE);
    }

    @Override
    public String getObjectCacheId(WorklogEntity src) {
        return src.getId().toString();
    }
}
