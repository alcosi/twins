package org.twins.face.mappers.rest.widget.wt011;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt011.FaceWT011Entity;
import org.twins.face.domain.widget.wt011.FaceWT011Config;
import org.twins.face.dto.rest.widget.wt011.FaceWT011DTOv1;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceConfigWT011Mapper extends FaceConfigMapper<FaceWT011Config, FaceWT011DTOv1, FaceWT011Entity> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT011Entity> faceWidgetRestDTOMapper;

    @MapperModePointerBinding(modes = FaceWT011Modes.FaceWT011Field2TwinClassFieldMode.class)
    protected final FaceConfigWT011ColumnMapper faceConfigWT011ColumnMapper;

    @Override
    public void map(FaceWT011Config src, FaceWT011DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        dst
                .setKey(src.getConfigEntity().getKey())
                .setLabel(I18nCacheHolder.addId(src.getConfigEntity().getLabelI18nId()))
                .setSubmitLabel(I18nCacheHolder.addId(src.getConfigEntity().getSubmitLabelI18nId()))
                .setCancelLabel(I18nCacheHolder.addId(src.getConfigEntity().getCancelLabelI18nId()))
                .setStyleClasses(StringUtils.splitToSet(src.getConfigEntity().getStyleClasses(), " "))
                .setColumns(faceConfigWT011ColumnMapper.convertCollection(src.getColumns(), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT011Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
    }
}
