package org.twins.face.mappers.rest.page.pg001;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.page.pg001.FacePG001Entity;
import org.twins.face.domain.page.pg001.FacePG001Config;
import org.twins.face.dto.rest.page.pg001.FacePG001DTOv1;
import org.twins.face.service.page.FacePG001Service;

import java.util.Collection;


/**
 * Maps a PG001 page variant resolved for the request — a {@link FacePG001Config}, assembled per request by
 * {@code FacePG001Service.getConfig}: the page row with its widget rows. The DTO is a rendering DTO: it carries
 * what the client renders, nothing of the config management (the validator rules belong to the admin DTOs). This
 * mapper has no show mode of its own; the nested widget mapper decides which related objects are added. Nothing
 * request-dependent is evaluated here; the only load is the entity relation the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigPG001Mapper extends FaceConfigMapper<FacePG001Config, FacePG001Entity, FacePG001DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceConfigPG001WidgetMapper faceConfigPG001WidgetMapper;
    protected final FacePG001Service facePG001Service;

    @Override
    public void map(FacePG001Config src, FacePG001DTOv1 dst, MapperContext mapperContext) throws Exception {
        FacePG001Entity config = src.getConfig();
        facePG001Service.loadFace(config);
        faceRestDTOMapper.map(config.getFace(), dst, faceContext(mapperContext));
        dst
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "))
                .setTitle(I18nCacheHolder.addId(config.getTitleI18nId()))
                .setWidgets(faceConfigPG001WidgetMapper.convertCollection(src.getWidgets(), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG001Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        facePG001Service.loadFace(configs(srcCollection));
    }
}
