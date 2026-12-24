package org.twins.face.mappers.rest.widget.wt007;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt007.FaceWT007Entity;
import org.twins.face.domain.widget.wt007.FaceWT007Config;
import org.twins.face.dto.rest.widget.wt007.FaceWT007DTOv1;

import java.util.Collection;


/**
 * Maps a WT007 transition buttons widget resolved for the request — a {@link FaceWT007Config}, assembled per
 * request by {@code FaceWT007Service.getConfig}: the pointed config row with its button rows. The DTO is a
 * rendering DTO: it carries what the client renders, nothing of the config management (the validator rules belong
 * to the admin DTOs). The config is rendered the same way on every request; the show modes only decide which
 * related objects are added — the pointed part through the base widget mapper, the transition and the icon of a
 * button through the button mapper. Nothing request-dependent is evaluated here.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT007Mapper extends FaceConfigMapper<FaceWT007Config, FaceWT007DTOv1, FaceWT007Entity> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT007Entity> faceWidgetRestDTOMapper;
    protected final FaceConfigWT007ButtonMapper faceConfigWT007ButtonMapper;

    @Override
    public void map(FaceWT007Config src, FaceWT007DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        dst
                .setGlue(src.getConfigEntity().getGlue())
                .setAlignVertical(src.getConfigEntity().getAlignVertical())
                .setStyleClasses(StringUtils.splitToSet(src.getConfigEntity().getStyleClasses(), " "))
                .setButtons(faceConfigWT007ButtonMapper.convertCollection(src.getButtons(), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT007Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
    }
}
