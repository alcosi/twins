package org.twins.core.mappers.rest.twinpointer;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinValidatorSetMode;
import org.twins.core.mappers.rest.validator.TwinValidatorSetRestDTOMapper;
import org.twins.core.service.twinpointer.TwinPointerValidatorRuleService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinPointerValidatorRuleMode.class)
public class TwinPointerValidatorRuleRestDTOMapper extends RestSimpleDTOMapper<TwinPointerValidatorRuleEntity, TwinPointerValidatorRuleDTOv1> {

    @MapperModePointerBinding(modes = TwinPointerMode.TwinPointerValidatorRule2TwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;

    @MapperModePointerBinding(modes = TwinValidatorSetMode.TwinPointerValidatorRule2TwinValidatorSetMode.class)
    private final TwinValidatorSetRestDTOMapper twinValidatorSetRestDTOMapper;

    private final TwinPointerValidatorRuleService twinPointerValidatorRuleService;

    @Override
    public void map(TwinPointerValidatorRuleEntity src, TwinPointerValidatorRuleDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinPointerValidatorRuleMode.DETAILED)) {
            case DETAILED ->
                    dst
                            .setId(src.getId())
                            .setTwinPointerId(src.getTwinPointerId())
                            .setTwinValidatorSetId(src.getTwinValidatorSetId());
            case SHORT ->
                    dst
                            .setId(src.getId());
        }
        if (mapperContext.hasModeButNot(TwinPointerMode.TwinPointerValidatorRule2TwinPointerMode.HIDE)) {
            twinPointerValidatorRuleService.loadTwinPointer(src);
            twinPointerRestDTOMapper.postpone(src.getTwinPointer(), mapperContext.forkOnPoint(TwinPointerMode.TwinPointerValidatorRule2TwinPointerMode.SHORT));
        }
        if (mapperContext.hasModeButNot(TwinValidatorSetMode.TwinPointerValidatorRule2TwinValidatorSetMode.HIDE)) {
            twinPointerValidatorRuleService.loadTwinValidatorSet(src);
            twinValidatorSetRestDTOMapper.postpone(src.getTwinValidatorSet(), mapperContext.forkOnPoint(TwinValidatorSetMode.TwinPointerValidatorRule2TwinValidatorSetMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinPointerValidatorRuleEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (srcCollection.isEmpty()) return;
        // Batch-load related entities (N+1 prevention)
        if (mapperContext.hasModeButNot(TwinPointerMode.TwinPointerValidatorRule2TwinPointerMode.HIDE)) {
            twinPointerValidatorRuleService.loadTwinPointer(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinValidatorSetMode.TwinPointerValidatorRule2TwinValidatorSetMode.HIDE)) {
            twinPointerValidatorRuleService.loadTwinValidatorSet(srcCollection);
        }
    }

    @Override
    public boolean hideMode(MapperContext mapperContext) {
        return mapperContext.hasModeOrEmpty(TwinPointerValidatorRuleMode.HIDE);
    }
}
