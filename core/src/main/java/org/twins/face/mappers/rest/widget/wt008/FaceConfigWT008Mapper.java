package org.twins.face.mappers.rest.widget.wt008;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigPointedMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt008.FaceWT008Entity;
import org.twins.face.domain.widget.wt008.FaceWT008Config;
import org.twins.face.dto.rest.widget.wt008.FaceConfigWT008DTOv1;


/**
 * Maps a WT008 comments widget resolved for the request — a pointed config ({@code FaceConfigPointed}), found per
 * request by {@code FaceWT008Service.getConfig}: the widget carries no request data of its own beyond the
 * pointed part. The DTO is a rendering DTO: it carries what the client renders, nothing of the config management.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT008Mapper extends FaceConfigPointedMapper<FaceWT008Config, FaceConfigWT008DTOv1, FaceWT008Entity> {

    @Override
    protected void mapWidget(FaceWT008Config src, FaceConfigWT008DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT008Entity config = src.getConfigEntity();
        dst
                .setKey(config.getKey())
                .setLabel(I18nCacheHolder.addId(config.getLabelI18nId()))
                .setTwinCommentSearchId(config.getTwinCommentSearchId())
                .setTwinCommentSearchParams(src.getTwinCommentSearchParams())
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "));
    }
}
