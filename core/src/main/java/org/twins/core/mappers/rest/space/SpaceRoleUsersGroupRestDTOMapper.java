package org.twins.core.mappers.rest.space;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.space.SpaceRoleUsersGroupDTOv1;
import org.twins.core.enums.sort.SpaceRoleUserGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.SpaceRoleMode;
import org.twins.core.mappers.rest.mappercontext.modes.SpaceRoleUserMode;
import org.twins.core.service.space.SpaceRoleUserService;

import java.util.Collection;
import java.util.Objects;

/**
 * Maps grouped counts over the space role user search. Only the space role is exposed as a related
 * object — the twin and the user ids stay plain: the caller renders them from the context it already
 * has (the pointed twin of the widget, the user rows of the table).
 */
@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = SpaceRoleUserMode.class)
public class SpaceRoleUsersGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<SpaceRoleUserEntity, SpaceRoleUserGroupField>, SpaceRoleUsersGroupDTOv1> {

    @MapperModePointerBinding(modes = SpaceRoleMode.SpaceRoleUser2SpaceRoleMode.class)
    private final SpaceRoleDTOMapper spaceRoleDTOMapper;

    private final SpaceRoleUserService spaceRoleUserService;

    @Override
    public void map(GroupResult<SpaceRoleUserEntity, SpaceRoleUserGroupField> src, SpaceRoleUsersGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst
                .setTwinId(entity.getTwinId())
                .setSpaceRoleId(entity.getSpaceRoleId())
                .setUserId(entity.getUserId())
                .setCount(src.getCount());
        if (needLoad(mapperContext, SpaceRoleMode.SpaceRoleUser2SpaceRoleMode.HIDE, src, SpaceRoleUserGroupField.spaceRoleId)) {
            spaceRoleUserService.loadSpaceRole(entity);
            spaceRoleDTOMapper.postpone(entity.getSpaceRole(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(SpaceRoleMode.SpaceRoleUser2SpaceRoleMode.SHORT)));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<SpaceRoleUserEntity, SpaceRoleUserGroupField>> srcCollection, MapperContext mapperContext) throws Exception {
        if (srcCollection.isEmpty()) {
            return;
        }
        var entityCollection = srcCollection.stream().map(GroupResult::getEntity).filter(Objects::nonNull).toList();
        if (entityCollection.isEmpty()) {
            return;
        }
        var sample = srcCollection.iterator().next();
        if (needLoad(mapperContext, SpaceRoleMode.SpaceRoleUser2SpaceRoleMode.HIDE, sample, SpaceRoleUserGroupField.spaceRoleId)) {
            spaceRoleUserService.loadSpaceRole(entityCollection);
        }
    }
}
