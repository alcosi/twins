package org.twins.core.mappers.rest.space;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedDTOv1;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.link.LinkRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.LinkMode;
import org.twins.core.mappers.rest.mappercontext.modes.SpaceRoleInvolveLinkedMode;
import org.twins.core.mappers.rest.mappercontext.modes.SpaceRoleMode;
import org.twins.core.mappers.rest.mappercontext.modes.UserMode;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.space.SpaceRoleInvolveLinkedService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = SpaceRoleInvolveLinkedMode.class)
public class SpaceRoleInvolveLinkedDTOMapper extends RestSimpleDTOMapper<SpaceRoleInvolveLinkedEntity, SpaceRoleInvolveLinkedDTOv1> {
    private final SpaceRoleInvolveLinkedService spaceRoleInvolveLinkedService;

    @MapperModePointerBinding(modes = SpaceRoleMode.SpaceRoleInvolveLinked2PropagationBySpaceRoleMode.class)
    private final SpaceRoleDTOMapper propagationBySpaceRoleDTOMapper;

    @MapperModePointerBinding(modes = SpaceRoleMode.SpaceRoleInvolveLinked2SpaceRoleMode.class)
    private final SpaceRoleDTOMapper spaceRoleDTOMapper;

    @MapperModePointerBinding(modes = LinkMode.SpaceRoleInvolveLinked2LinkMode.class)
    private final LinkRestDTOMapper linkRestDTOMapper;

    @MapperModePointerBinding(modes = UserMode.SpaceRoleInvolveLinked2UserMode.class)
    private final UserRestDTOMapper userRestDTOMapper;

    @Override
    public void map(SpaceRoleInvolveLinkedEntity src, SpaceRoleInvolveLinkedDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(SpaceRoleInvolveLinkedMode.DETAILED)) {
            case DETAILED ->
                    dst
                            .setId(src.getId())
                            .setPropagationBySpaceRoleId(src.getPropagationBySpaceRoleId())
                            .setLinkId(src.getLinkId())
                            .setForwardElseBackward(src.getForwardElseBackward())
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

        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveLinked2PropagationBySpaceRoleMode.HIDE)) {
            dst.setPropagationBySpaceRoleId(src.getPropagationBySpaceRoleId());
            spaceRoleInvolveLinkedService.loadPropagationBySpaceRole(src);
            propagationBySpaceRoleDTOMapper.postpone(src.getPropagationBySpaceRole(),
                    mapperContext.forkOnPoint(SpaceRoleMode.SpaceRoleInvolveLinked2PropagationBySpaceRoleMode.SHORT));
        }
        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveLinked2SpaceRoleMode.HIDE)) {
            dst.setSpaceRoleId(src.getSpaceRoleId());
            spaceRoleInvolveLinkedService.loadSpaceRole(src);
            spaceRoleDTOMapper.postpone(src.getSpaceRole(),
                    mapperContext.forkOnPoint(SpaceRoleMode.SpaceRoleInvolveLinked2SpaceRoleMode.SHORT));
        }
        if (mapperContext.hasModeButNot(LinkMode.SpaceRoleInvolveLinked2LinkMode.HIDE)) {
            dst.setLinkId(src.getLinkId());
            spaceRoleInvolveLinkedService.loadLink(src);
            linkRestDTOMapper.postpone(src.getLink(),
                    mapperContext.forkOnPoint(LinkMode.SpaceRoleInvolveLinked2LinkMode.SHORT));
        }
        if (mapperContext.hasModeButNot(UserMode.SpaceRoleInvolveLinked2UserMode.HIDE)) {
            dst.setCreatedByUserId(src.getCreatedByUserId());
            spaceRoleInvolveLinkedService.loadCreatedByUser(src);
            userRestDTOMapper.postpone(src.getCreatedByUser(),
                    mapperContext.forkOnPoint(UserMode.SpaceRoleInvolveLinked2UserMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<SpaceRoleInvolveLinkedEntity> srcCollection, MapperContext mapperContext) throws Exception {
        if (srcCollection.isEmpty()) {
            return;
        }
        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveLinked2PropagationBySpaceRoleMode.HIDE)) {
            spaceRoleInvolveLinkedService.loadPropagationBySpaceRole(srcCollection);
        }
        if (mapperContext.hasModeButNot(SpaceRoleMode.SpaceRoleInvolveLinked2SpaceRoleMode.HIDE)) {
            spaceRoleInvolveLinkedService.loadSpaceRole(srcCollection);
        }
        if (mapperContext.hasModeButNot(LinkMode.SpaceRoleInvolveLinked2LinkMode.HIDE)) {
            spaceRoleInvolveLinkedService.loadLink(srcCollection);
        }
        if (mapperContext.hasModeButNot(UserMode.SpaceRoleInvolveLinked2UserMode.HIDE)) {
            spaceRoleInvolveLinkedService.loadCreatedByUser(srcCollection);
        }
    }

    @Override
    public boolean hideMode(MapperContext mapperContext) {
        return mapperContext.hasModeOrEmpty(SpaceRoleInvolveLinkedMode.HIDE);
    }

    @Override
    public String getObjectCacheId(SpaceRoleInvolveLinkedEntity src) {
        return src.getId().toString();
    }
}
