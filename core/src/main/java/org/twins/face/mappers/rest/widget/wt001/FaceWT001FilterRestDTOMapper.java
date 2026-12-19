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
import org.twins.face.dao.widget.wt001.FaceWT001FilterEntity;
import org.twins.face.dto.rest.widget.wt001.FaceWT001FilterDTOv1;
import org.twins.face.service.widget.FaceWT001FilterService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceWT001FilterRestDTOMapper extends RestSimpleDTOMapper<FaceWT001FilterEntity, FaceWT001FilterDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    private final FaceWT001FilterService faceWT001FilterService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(FaceWT001FilterEntity src, FaceWT001FilterDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001FilterService.loadTwinClassFields(src);
        // the cascade is a chain, not a tree: each filter has at most one nested filter, preloaded
        // (with the whole chain) by FaceWT001FilterService.loadFilters. A variant-hidden chain filter
        // cuts the rest of the chain - the narrowing below it loses its anchor.
        FaceWT001FilterEntity chainFilterEntity = faceWT001FilterService.filterVariant(src.getChainFilter());
        //endless looping is impossible: parent cycles are rejected by the face_wt001_filter hierarchy tree triggers
        FaceWT001FilterDTOv1 chainFilter = chainFilterEntity == null ? null : convert(chainFilterEntity, mapperContext);
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClassField().getNameI18nId()))
                .setOrder(src.getOrder())
                .setSearchId(src.getSearchId())
                .setTwinClassFieldId(src.getTwinClassFieldId())
                .setChainFilter(chainFilter);

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(src.getTwinClassField(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001Filter2TwinClassFieldMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceWT001Id(src.getFaceWT001Id())
                    .setParentFaceFilterId(src.getParentFaceFilterId())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceWT001FilterService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001FilterEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001FilterService.loadTwinClassFields(srcCollection);
        // children need no batch loading here: the cascade chains are preloaded by
        // FaceWT001FilterService.loadFilters at the widget level
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceWT001FilterService.loadTwinPointerValidatorRules(srcCollection);
    }
}
