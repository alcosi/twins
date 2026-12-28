package org.twins.core.mappers.rest.space;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.domain.space.SpaceRoleInvolveLinkedUpdate;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.i18n.I18nSaveRestDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class SpaceRoleInvolveLinkedUpdateDTOReverseMapper extends RestSimpleDTOMapper<SpaceRoleInvolveLinkedUpdateDTOv1, SpaceRoleInvolveLinkedUpdate> {
    private final I18nSaveRestDTOReverseMapper i18nSaveRestDTOReverseMapper;

    @Override
    public void map(SpaceRoleInvolveLinkedUpdateDTOv1 src, SpaceRoleInvolveLinkedUpdate dst, MapperContext mapperContext) throws Exception {
        I18nEntity nameI18n = i18nSaveRestDTOReverseMapper.convert(src.getNameI18n(), mapperContext);
        I18nEntity descriptionI18n = i18nSaveRestDTOReverseMapper.convert(src.getDescriptionI18n(), mapperContext);
        dst.setId(src.getId());
        dst
                .setNameI18n(nameI18n)
                .setDescriptionI18n(descriptionI18n)
                .setSpaceRoleInvolveLinked(
                        new SpaceRoleInvolveLinkedEntity()
                                .setPropagationBySpaceRoleId(src.getPropagationBySpaceRoleId())
                                .setLinkId(src.getLinkId())
                                .setForwardElseBackward(src.getForwardElseBackward())
                                .setSpaceRoleId(src.getSpaceRoleId()));
    }
}
