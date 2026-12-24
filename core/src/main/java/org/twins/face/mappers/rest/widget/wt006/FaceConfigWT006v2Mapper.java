package org.twins.face.mappers.rest.widget.wt006;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt006.FaceWT006Entity;
import org.twins.face.domain.widget.wt006.FaceWT006Config;
import org.twins.face.dto.rest.widget.wt006.FaceWT006DTOv2;

import java.util.Collection;


@Component
@RequiredArgsConstructor
public class FaceConfigWT006v2Mapper extends FaceConfigMapper<FaceWT006Config, FaceWT006DTOv2, FaceWT006Entity> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT006Entity> faceWidgetRestDTOMapper;
    private final FaceConfigWT006v2FieldMapper faceConfigWT006v2FieldMapper;

    @Override
    public void map(FaceWT006Config src, FaceWT006DTOv2 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);

        dst
                .setLabel(I18nCacheHolder.addId(src.getConfigEntity().getLabelI18nId()))
                .setStyleClasses(src.getConfigEntity().getStyleClasses())
                .setTwinClassFieldSearchId(src.getConfigEntity().getTwinClassFieldSearchId())
                .setFields(faceConfigWT006v2FieldMapper.convertCollection(src.getFields(), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT006Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
        // the fields arrive resolved by the config assembly (FaceWT006Service.getConfig): nothing to load here
    }
}
