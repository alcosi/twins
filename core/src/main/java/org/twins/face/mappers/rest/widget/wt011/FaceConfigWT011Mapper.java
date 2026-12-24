package org.twins.face.mappers.rest.widget.wt011;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigPointedMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt011.FaceWT011Entity;
import org.twins.face.domain.widget.wt011.FaceWT011Config;
import org.twins.face.dto.rest.widget.wt011.FaceConfigWT011DTOv1;


@Component
@RequiredArgsConstructor
public class FaceConfigWT011Mapper extends FaceConfigPointedMapper<FaceWT011Config, FaceConfigWT011DTOv1, FaceWT011Entity> {
    @MapperModePointerBinding(modes = FaceWT011Modes.FaceWT011Field2TwinClassFieldMode.class)
    protected final FaceConfigWT011ColumnMapper faceConfigWT011ColumnMapper;

    @Override
    protected void mapWidget(FaceWT011Config src, FaceConfigWT011DTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setKey(src.getConfigEntity().getKey())
                .setLabel(I18nCacheHolder.addId(src.getConfigEntity().getLabelI18nId()))
                .setSubmitLabel(I18nCacheHolder.addId(src.getConfigEntity().getSubmitLabelI18nId()))
                .setCancelLabel(I18nCacheHolder.addId(src.getConfigEntity().getCancelLabelI18nId()))
                .setStyleClasses(StringUtils.splitToSet(src.getConfigEntity().getStyleClasses(), " "))
                .setColumns(faceConfigWT011ColumnMapper.convertCollection(src.getColumns(), mapperContext));
    }
}
