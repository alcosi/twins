package org.twins.core.mappers.rest.space;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;
import org.twins.core.dto.rest.space.SpaceRoleInvolveHeadDTOv1;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.SpaceRoleInvolveHeadMode;
import org.twins.core.mappers.rest.mappercontext.modes.SpaceRoleMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserMode;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.space.SpaceRoleInvolveHeadService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = SpaceRoleInvolveHeadMode.class)
public class SpaceRoleInvolveHeadDTOMapper extends RestSimpleDTOMapper<SpaceRoleInvolveHeadEntity, SpaceRoleInvolveHeadDTOv1> {
    private final SpaceRoleInvolveHeadService spaceRoleInvolveHeadService;

    @MapperModePointerBinding(modes = SpaceRoleMode.SpaceRoleInvolveHead2PropagationBySpaceRoleMode.class)
    private final SpaceRoleDTOMapper propagationBySpaceRoleDTOMapper;

    @MapperModePointerBinding(modes = SpaceRoleMode.SpaceRoleInvolveHead2SpaceRoleMode.class)
    private final SpaceRoleDTOMapper spaceRoleDTOMapper;

    @MapperModePointerBinding(modes = UserMode.SpaceRoleInvolveHead2UserMode.class)
    private final UserRestDTOMapper userRestDTOMapper;

    @Override
    public void map(SpaceRoleInvolveHeadEntity src, SpaceRoleInvolveHeadDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(SpaceRoleInvolveHeadMode.DETAILED)) {
            case DETAILED ->
                    dst
                            .setId(src.getId())
                            .setPropagationBySpaceRoleId(src.getPropagationBySpaceRoleId())
                            .setSpaceRoleId(src.getSpaceRoleId())
                            .setName(I18nCacheHolder.addId(src.getNameI18NId()))
                            .setDescription(I18nCacheHolder.addId(src.getDescriptionI18NId()))
                            .setCreatedByUserId(src.getCreatedByUserId())
                            .setCreatedAt(src.getCreatedAt() != null ? src.getCreatedAt().toLocalDateTime() : null);
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setPropagationBySpaceRoleId(src.getPropagationBySpaceRoleId())
                            .setSpaceRoleId(src.getSpaceRoleId())
                            .setName(I18nCacheHolder.addId(src.getNameI18NId()));
        }

        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveHead2PropagationBySpaceRoleMode.HIDE)) {
            dst.setPropagationBySpaceRoleId(src.getPropagationBySpaceRoleId());
            spaceRoleInvolveHeadService.loadPropagationBySpaceRole(src);
            propagationBySpaceRoleDTOMapper.postpone(src.getPropagationBySpaceRole(),
                    mapperContext.forkOnPoint(SpaceRoleMode.SpaceRoleInvolveHead2PropagationBySpaceRoleMode.SHORT));
        }
        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveHead2SpaceRoleMode.HIDE)) {
            dst.setSpaceRoleId(src.getSpaceRoleId());
            spaceRoleInvolveHeadService.loadSpaceRole(src);
            spaceRoleDTOMapper.postpone(src.getSpaceRole(),
                    mapperContext.forkOnPoint(SpaceRoleMode.SpaceRoleInvolveHead2SpaceRoleMode.SHORT));
        }
        if (mapperContext.hasModeButNot(UserMode.SpaceRoleInvolveHead2UserMode.HIDE)) {
            dst.setCreatedByUserId(src.getCreatedByUserId());
            spaceRoleInvolveHeadService.loadCreatedByUser(src);
            userRestDTOMapper.postpone(src.getCreatedByUser(),
                    mapperContext.forkOnPoint(UserMode.SpaceRoleInvolveHead2UserMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<SpaceRoleInvolveHeadEntity> srcCollection, MapperContext mapperContext) throws Exception {
        if (srcCollection.isEmpty()) {
            return;
        }
        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveHead2PropagationBySpaceRoleMode.HIDE)) {
            spaceRoleInvolveHeadService.loadPropagationBySpaceRole(srcCollection);
        }
        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveHead2SpaceRoleMode.HIDE)) {
            spaceRoleInvolveHeadService.loadSpaceRole(srcCollection);
        }
        if (mapperContext.hasModeButNot(UserMode.SpaceRoleInvolveHead2UserMode.HIDE)) {
            spaceRoleInvolveHeadService.loadCreatedByUser(srcCollection);
        }
    }

    @Override
    public boolean hideMode(MapperContext mapperContext) {
        return mapperContext.hasModeOrEmpty(SpaceRoleInvolveHeadMode.HIDE);
    }

    @Override
    public String getObjectCacheId(SpaceRoleInvolveHeadEntity src) {
        return src.getId().toString();
    }
}
