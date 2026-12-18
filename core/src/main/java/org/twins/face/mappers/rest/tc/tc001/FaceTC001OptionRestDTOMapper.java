package org.twins.face.mappers.rest.tc.tc001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinpointer.TwinPointerRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.face.dao.tc.tc001.FaceTC001OptionEntity;
import org.twins.face.dto.rest.tc.tc001.FaceTC001OptionDTOv1;
import org.twins.face.service.tc.FaceTC001OptionService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceTC001OptionRestDTOMapper  extends RestSimpleDTOMapper<FaceTC001OptionEntity, FaceTC001OptionDTOv1> {
    private final FaceTwinPointerService faceTwinPointerService;
    private final FaceTC001OptionService faceTC001OptionService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    @MapperModePointerBinding(modes = FaceTC001Modes.FaceTC001Option2HeadTwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;

    @Override
    public void map(FaceTC001OptionEntity src, FaceTC001OptionDTOv1 dst, MapperContext mapperContext) throws Exception {
        TwinEntity headTwin = src.getHeadTwinPointerId() == null ? null : faceTwinPointerService.getPointer(src.getHeadTwinPointerId());
        dst
                .setId(src.getId())
                .setClassSelectorLabel(I18nCacheHolder.addId(src.getClassSelectorLabelI18nId()))
                .setTwinClassSearchId(src.getTwinClassSearchId())
                .setPointedHeadTwinId(headTwin == null ? null : headTwin.getId())
                .setClassSelectorLabel(I18nCacheHolder.addId(src.getClassSelectorLabelI18nId()))
                .setTwinClassFieldSearchId(src.getTwinClassFieldSearchId())
                .setTwinClassId(src.getTwinClassId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId()));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceTC001Id(src.getFaceTC001Id())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId())
                    .setHeadTwinPointerId(src.getHeadTwinPointerId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceTC001OptionService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
            if (mapperContext.hasModeButNot(FaceTC001Modes.FaceTC001Option2HeadTwinPointerMode.HIDE)) {
                faceTC001OptionService.loadHeadTwinPointers(src);
                twinPointerRestDTOMapper.postpone(src.getHeadTwinPointer(), mapperContext.forkOnPoint(FaceTC001Modes.FaceTC001Option2HeadTwinPointerMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceTC001OptionEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                faceTC001OptionService.loadTwinPointerValidatorRules(srcCollection);
            if (mapperContext.hasModeButNot(FaceTC001Modes.FaceTC001Option2HeadTwinPointerMode.HIDE))
                faceTC001OptionService.loadHeadTwinPointers(srcCollection);
        }
    }
}
