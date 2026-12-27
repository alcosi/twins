package org.twins.face.mappers.rest.widget.wt013;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigPointedMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt013.FaceWT013Entity;
import org.twins.face.domain.widget.wt013.FaceWT013Config;
import org.twins.face.dto.rest.widget.wt013.FaceConfigWT013DTOv1;


/**
 * Maps a WT013 space members widget resolved for the request — a pointed config ({@code FaceConfigPointed}),
 * found per request by {@code FaceWT013Service.getConfig}: the widget carries no request data of its own beyond
 * the pointed part. The DTO is a rendering DTO: it carries what the client renders, nothing of the config
 * management.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT013Mapper extends FaceConfigPointedMapper<FaceWT013Config, FaceConfigWT013DTOv1, FaceWT013Entity> {

    @Override
    protected void mapWidget(FaceWT013Config src, FaceConfigWT013DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT013Entity config = src.getConfigEntity();
        dst
                .setKey(config.getKey())
                .setLabel(I18nCacheHolder.addId(config.getLabelI18nId()))
                .setSpaceRoleUserSearchId(config.getSpaceRoleUserSearchId())
                .setSpaceRoleUserSearchParams(src.getSpaceRoleUserSearchParams())
                .setSpaceRoleSearchId(config.getSpaceRoleSearchId())
                .setSpaceRoleSearchParams(src.getSpaceRoleSearchParams())
                .setUserSearchId(config.getUserSearchId())
                .setUserSearchParams(src.getUserSearchParams())
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "));
    }
}
