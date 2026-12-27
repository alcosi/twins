package org.twins.face.mappers.rest.widget.wt006;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigPointedMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt006.FaceWT006Entity;
import org.twins.face.domain.widget.wt006.FaceWT006Config;
import org.twins.face.dto.rest.widget.wt006.FaceConfigWT006DTOv2;


@Component
@RequiredArgsConstructor
public class FaceConfigWT006v2Mapper extends FaceConfigPointedMapper<FaceWT006Config, FaceConfigWT006DTOv2, FaceWT006Entity> {
    private final FaceConfigWT006v2FieldMapper faceConfigWT006v2FieldMapper;

    // the fields arrive resolved by the config assembly (FaceWT006Service.getConfig): nothing to batch-load
    @Override
    protected void mapWidget(FaceWT006Config src, FaceConfigWT006DTOv2 dst, MapperContext mapperContext) throws Exception {
        dst
                .setLabel(I18nCacheHolder.addId(src.getConfigEntity().getLabelI18nId()))
                .setStyleClasses(src.getConfigEntity().getStyleClasses())
                .setTwinClassFieldSearchId(src.getConfigEntity().getTwinClassFieldSearchId())
                .setTwinClassFieldSearchParams(src.getTwinClassFieldSearchParams())
                .setFields(faceConfigWT006v2FieldMapper.convertCollection(src.getFields(), mapperContext));
    }
}
