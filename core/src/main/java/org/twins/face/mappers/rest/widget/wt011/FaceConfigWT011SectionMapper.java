package org.twins.face.mappers.rest.widget.wt011;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt011.FaceWT011SectionEntity;
import org.twins.face.domain.widget.wt011.FaceWT011SectionConfig;
import org.twins.face.dto.rest.widget.wt011.FaceConfigWT011SectionDTOv1;

@Component
@RequiredArgsConstructor
public class FaceConfigWT011SectionMapper extends RestSimpleDTOMapper<FaceWT011SectionConfig, FaceConfigWT011SectionDTOv1> {

    @MapperModePointerBinding(modes = FaceWT011Modes.FaceWT011Field2TwinClassFieldMode.class)
    private final FaceConfigWT011RowMapper faceConfigWT011RowMapper;

    @Override
    public void map(FaceWT011SectionConfig src, FaceConfigWT011SectionDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT011SectionEntity section = src.getConfigEntity();
        dst
                .setId(section.getId())
                .setLabel(I18nCacheHolder.addId(section.getLabelI18nId()))
                .setOrder(section.getOrder())
                .setStyleClasses(StringUtils.splitToSet(section.getStyleClasses(), " "))
                .setFaceWT011ColumnId(section.getFaceWT011ColumnId())
                .setRows(faceConfigWT011RowMapper.convertCollection(src.getRows(), mapperContext));
    }

}
