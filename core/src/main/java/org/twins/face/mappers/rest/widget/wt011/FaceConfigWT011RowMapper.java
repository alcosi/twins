package org.twins.face.mappers.rest.widget.wt011;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt011.FaceWT011RowEntity;
import org.twins.face.domain.widget.wt011.FaceWT011RowConfig;
import org.twins.face.dto.rest.widget.wt011.FaceConfigWT011RowDTOv1;

@Component
@RequiredArgsConstructor
public class FaceConfigWT011RowMapper extends RestSimpleDTOMapper<FaceWT011RowConfig, FaceConfigWT011RowDTOv1> {

    @MapperModePointerBinding(modes = FaceWT011Modes.FaceWT011Field2TwinClassFieldMode.class)
    private final FaceConfigWT011FieldMapper faceConfigWT011FieldMapper;

    @Override
    public void map(FaceWT011RowConfig src, FaceConfigWT011RowDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT011RowEntity row = src.getConfigEntity();
        dst
                .setId(row.getId())
                .setOrder(row.getOrder())
                .setAllowWrap(row.getAllowWrap())
                .setStyleClasses(StringUtils.splitToSet(row.getStyleClasses(), " "))
                .setFaceWT011SectionId(row.getFaceWT011SectionId())
                .setFields(faceConfigWT011FieldMapper.convertCollection(src.getFields(), mapperContext));
    }

}
