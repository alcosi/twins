package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigRootMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.domain.page.pg002.FacePG002Config;
import org.twins.face.dto.rest.page.pg002.FacePG002DTOv1;


/**
 * Maps a PG002 page variant resolved for the request — a {@link FacePG002Config}, assembled per request by
 * {@code FacePG002Service.getConfig}: the page row with its widgets and its tab tree. The DTO is a rendering
 * DTO: it carries what the client renders, nothing of the config management (the validator rules belong to the
 * admin DTOs). This mapper has no show mode of its own; the nested mappers decide which related objects are
 * added. Nothing request-dependent is evaluated here; the only load is the entity relation the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigPG002Mapper extends FaceConfigRootMapper<FacePG002Config, FacePG002DTOv1, FacePG002Entity> {
    protected final FaceConfigPG002WidgetMapper faceConfigPG002WidgetMapper;
    protected final FaceConfigPG002TabMapper faceConfigPG002TabMapper;

    @Override
    public void map(FacePG002Config src, FacePG002DTOv1 dst, MapperContext mapperContext) throws Exception {
        FacePG002Entity config = src.getConfigEntity();
        mapFace(config, dst, mapperContext);
        dst
                .setLayout(config.getLayout())
                .setTitle(I18nCacheHolder.addId(config.getTitleI18nId()))
                .setWidgets(faceConfigPG002WidgetMapper.convertCollection(src.getWidgets(), mapperContext))
                .setTabs(faceConfigPG002TabMapper.convertCollection(src.getTabs(), mapperContext));
    }
}
