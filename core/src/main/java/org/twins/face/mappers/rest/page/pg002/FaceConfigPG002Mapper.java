package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.domain.page.pg002.FacePG002Config;
import org.twins.face.dto.rest.page.pg002.FacePG002DTOv1;
import org.twins.face.service.page.FacePG002Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * Maps a PG002 page variant resolved for the request — a {@link FacePG002Config}, assembled per request by
 * {@code FacePG002Service.getConfig}: the page row with its widgets and its tab tree. The DTO is a rendering
 * DTO: it carries what the client renders, nothing of the config management (the validator rules belong to the
 * admin DTOs). This mapper has no show mode of its own; the nested mappers decide which related objects are
 * added. Nothing request-dependent is evaluated here; the only load is the entity relation the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigPG002Mapper extends RestSimpleDTOMapper<FacePG002Config, FacePG002DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceConfigPG002WidgetMapper faceConfigPG002WidgetMapper;
    protected final FaceConfigPG002TabMapper faceConfigPG002TabMapper;
    protected final FacePG002Service facePG002Service;

    @Override
    public void map(FacePG002Config src, FacePG002DTOv1 dst, MapperContext mapperContext) throws Exception {
        FacePG002Entity config = src.getConfig();
        facePG002Service.loadFace(config);
        faceRestDTOMapper.map(config.getFace(), dst, faceContext(mapperContext));
        dst
                .setLayout(config.getLayout())
                .setTitle(I18nCacheHolder.addId(config.getTitleI18nId()))
                .setWidgets(faceConfigPG002WidgetMapper.convertCollection(src.getWidgets(), mapperContext))
                .setTabs(faceConfigPG002TabMapper.convertCollection(src.getTabs(), mapperContext));
    }

    /**
     * The face part of the page DTO in its single detail level: the base face mapper reads {@code FaceMode}, and
     * the mode of the request does not matter for a rendered config.
     */
    private static MapperContext faceContext(MapperContext mapperContext) {
        return mapperContext.fork().setMode(FaceMode.DETAILED);
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        List<FacePG002Entity> configs = new ArrayList<>(srcCollection.size());
        for (FacePG002Config src : srcCollection)
            configs.add(src.getConfig());
        facePG002Service.loadFace(configs);
    }
}
