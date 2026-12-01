package org.twins.face.mappers.rest.widget.wt011;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt011.FaceWT011FieldEntity;
import org.twins.face.dao.widget.wt011.FaceWT011RowEntity;
import org.twins.face.dto.rest.widget.wt011.FaceWT011RowDTOv1;
import org.twins.face.service.widget.FaceWT011FieldService;
import org.twins.face.service.widget.FaceWT011RowService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceWT011RowRestDTOMapper extends RestSimpleDTOMapper<FaceWT011RowEntity, FaceWT011RowDTOv1> {
    private final FaceWT011RowService faceWT011RowService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    private final FaceWT011FieldService faceWT011FieldService;

    @MapperModePointerBinding(modes = FaceWT011Modes.FaceWT011Field2TwinClassFieldMode.class)
    private final FaceWT011FieldRestDTOMapper faceWT011FieldRestDTOMapper;

    @Override
    public void map(FaceWT011RowEntity src, FaceWT011RowDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT011RowService.loadFields(src);
        dst
                .setId(src.getId())
                .setOrder(src.getOrder())
                .setAllowWrap(src.getAllowWrap())
                .setStyleClasses(StringUtils.splitToSet(src.getStyleClasses(), " "))
                .setFields(faceWT011FieldRestDTOMapper.convertCollection(
                        faceWT011FieldService.filterVariants(src.getFields(), FaceWT011FieldEntity::getOrder), mapperContext));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT011SectionId(src.getFaceWT011SectionId())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT011RowService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT011RowEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT011RowService.loadFields(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT011RowService.loadTwinPointerValidatorRules(srcCollection);
    }
}
