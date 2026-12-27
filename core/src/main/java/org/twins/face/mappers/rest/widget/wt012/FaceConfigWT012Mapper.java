package org.twins.face.mappers.rest.widget.wt012;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigPointedMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt012.FaceWT012Entity;
import org.twins.face.domain.widget.wt012.FaceWT012Config;
import org.twins.face.dto.rest.widget.wt012.FaceConfigWT012DTOv1;


/**
 * Maps a WT012 worklog widget resolved for the request — a pointed config ({@code FaceConfigPointed}), found per
 * request by {@code FaceWT012Service.getConfig}: the widget carries no request data of its own beyond the
 * pointed part. The DTO is a rendering DTO: it carries what the client renders, nothing of the config management.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT012Mapper extends FaceConfigPointedMapper<FaceWT012Config, FaceConfigWT012DTOv1, FaceWT012Entity> {

    @Override
    protected void mapWidget(FaceWT012Config src, FaceConfigWT012DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT012Entity config = src.getConfigEntity();
        dst
                .setKey(config.getKey())
                .setLabel(I18nCacheHolder.addId(config.getLabelI18nId()))
                .setWorklogSearchId(config.getWorklogSearchId())
                .setWorklogSearchParams(src.getWorklogSearchParams())
                .setAlienUserSearchId(config.getAlienUserSearchId())
                .setAlienUserSearchParams(src.getAlienUserSearchParams())
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "));
    }
}
