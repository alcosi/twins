package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001GroupingEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001GroupingDTOv1;
import org.twins.face.service.widget.FaceWT001GroupingService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceWT001GroupingRestDTOMapper extends RestSimpleDTOMapper<FaceWT001GroupingEntity, FaceWT001GroupingDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Grouping2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    private final FaceWT001GroupingService faceWT001GroupingService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(FaceWT001GroupingEntity src, FaceWT001GroupingDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001GroupingService.loadTwinClassFields(src);
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClassField().getNameI18nId()))
                .setOrder(src.getOrder())
                .setByDefault(src.getByDefault())
                .setTwinClassFieldId(src.getTwinClassFieldId());

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001Grouping2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(src.getTwinClassField(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001Grouping2TwinClassFieldMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(src.getFaceWT001Id())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT001GroupingService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001GroupingEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001GroupingService.loadTwinClassFields(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT001GroupingService.loadTwinPointerValidatorRules(srcCollection);
    }
}
