package org.twins.face.mappers.rest.widget.wt002;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt002.FaceWT002Entity;
import org.twins.face.domain.widget.wt002.FaceWT002Config;
import org.twins.face.dto.rest.widget.wt002.FaceWT002DTOv1;

import java.util.Collection;


/**
 * Maps a WT002 twin-create widget resolved for the request — a {@link FaceWT002Config}, assembled per request by
 * {@code FaceWT002Service.getConfig}: the pointed config row with its button rows valid for the twin. The DTO is a
 * rendering DTO: it carries what the client renders, nothing of the config management (the validator rules belong
 * to the admin DTOs). The config is rendered the same way on every request; the show modes only decide which
 * related objects are added — the pointed part through the base widget mapper, the modal face and the icon of a
 * button through the button mapper. Nothing request-dependent is evaluated here.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT002Mapper extends FaceConfigMapper<FaceWT002Config, FaceWT002DTOv1, FaceWT002Entity> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT002Entity> faceWidgetRestDTOMapper;
    protected final FaceConfigWT002ButtonMapper faceConfigWT002ButtonMapper;

    @Override
    public void map(FaceWT002Config src, FaceWT002DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        dst
                .setKey(src.getConfigEntity().getKey())
                .setStyleClasses(StringUtils.splitToSet(src.getConfigEntity().getStyleClasses(), " "))
                .setButtons(faceConfigWT002ButtonMapper.convertCollection(src.getButtons(), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT002Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
    }
}
