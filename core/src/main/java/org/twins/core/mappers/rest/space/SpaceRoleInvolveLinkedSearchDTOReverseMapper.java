package org.twins.core.mappers.rest.space;

import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleInvolveLinkedSearch;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class SpaceRoleInvolveLinkedSearchDTOReverseMapper extends RestSimpleDTOMapper<SpaceRoleInvolveLinkedSearchDTOv1, SpaceRoleInvolveLinkedSearch> {
    @Override
    public void map(SpaceRoleInvolveLinkedSearchDTOv1 src, SpaceRoleInvolveLinkedSearch dst, MapperContext mapperContext) {
        if (src == null) {
            return;
        }
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setPropagationBySpaceRoleIdList(src.getPropagationBySpaceRoleIdList())
                .setPropagationBySpaceRoleIdExcludeList(src.getPropagationBySpaceRoleIdExcludeList())
                .setSpaceRoleIdList(src.getSpaceRoleIdList())
                .setSpaceRoleIdExcludeList(src.getSpaceRoleIdExcludeList())
                .setLinkIdList(src.getLinkIdList())
                .setLinkIdExcludeList(src.getLinkIdExcludeList())
                .setForwardElseBackward(src.getForwardElseBackward())
                .setNameI18nLikeList(src.getNameI18nLikeList())
                .setNameI18nNotLikeList(src.getNameI18nNotLikeList())
                .setDescriptionI18nLikeList(src.getDescriptionI18nLikeList())
                .setDescriptionI18nNotLikeList(src.getDescriptionI18nNotLikeList());
    }
}
