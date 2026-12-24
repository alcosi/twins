package org.twins.face.mappers.rest.widget.wt011;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt011.FaceWT011ColumnEntity;
import org.twins.face.domain.widget.wt011.FaceWT011ColumnConfig;
import org.twins.face.dto.rest.widget.wt011.FaceConfigWT011ColumnDTOv1;

@Component
@RequiredArgsConstructor
public class FaceConfigWT011ColumnMapper extends RestSimpleDTOMapper<FaceWT011ColumnConfig, FaceConfigWT011ColumnDTOv1> {

    @MapperModePointerBinding(modes = FaceWT011Modes.FaceWT011Field2TwinClassFieldMode.class)
    private final FaceConfigWT011SectionMapper faceConfigWT011SectionMapper;

    @Override
    public void map(FaceWT011ColumnConfig src, FaceConfigWT011ColumnDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT011ColumnEntity column = src.getConfigEntity();
        dst
                .setId(column.getId())
                .setOrder(column.getOrder())
                .setWidthWeight(column.getWidthWeight())
                .setAdaptiveOrder(column.getAdaptiveOrder())
                .setStyleClasses(StringUtils.splitToSet(column.getStyleClasses(), " "))
                .setFaceWT011Id(column.getFaceWT011Id())
                .setSections(faceConfigWT011SectionMapper.convertCollection(src.getSections(), mapperContext));
    }

}
