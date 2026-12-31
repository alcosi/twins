package org.twins.core.mappers.rest.space;

import org.springframework.stereotype.Component;
import org.twins.core.domain.search.SpaceRoleInvolveHeadSearch;
import org.twins.core.dto.rest.space.SpaceRoleInvolveHeadSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class SpaceRoleInvolveHeadSearchDTOReverseMapper extends RestSimpleDTOMapper<SpaceRoleInvolveHeadSearchDTOv1, SpaceRoleInvolveHeadSearch> {
    @Override
    public void map(SpaceRoleInvolveHeadSearchDTOv1 src, SpaceRoleInvolveHeadSearch dst, MapperContext mapperContext) {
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
                .setNameI18nLikeList(src.getNameI18nLikeList())
                .setNameI18nNotLikeList(src.getNameI18nNotLikeList())
                .setDescriptionI18nLikeList(src.getDescriptionI18nLikeList())
                .setDescriptionI18nNotLikeList(src.getDescriptionI18nNotLikeList());
    }
}
