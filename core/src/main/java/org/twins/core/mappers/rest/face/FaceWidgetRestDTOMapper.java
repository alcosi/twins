package org.twins.core.mappers.rest.face;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.mappers.rest.twinpointer.TwinPointerRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.core.service.face.FaceService;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;

import java.util.Collection;


@Component
@RequiredArgsConstructor
public class FaceWidgetRestDTOMapper<E extends FacePointedEntity> extends RestSimpleDTOMapper<PointedFace<E>, FaceWidgetDTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceService faceService;
    @MapperModePointerBinding(modes = TwinMode.FaceWidget2TwinMode.class)
    protected final TwinRestDTOMapperV2 twinRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerMode.FaceWidget2TwinPointerMode.class)
    protected final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    protected final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(PointedFace<E> src, FaceWidgetDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceService.loadFace(src);
        faceRestDTOMapper.map(src.getConfig().getFace(), dst, mapperContext);
        dst.setPointedTwinId(src.getTargetTwinId());
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(src);
            twinRestDTOMapper.postpone(src.getTargetTwin(), mapperContext.forkOnPoint(TwinMode.FaceWidget2TwinMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            // MANAGED is gated declaratively by @ProtectedBy on FaceMode.MANAGED (TWINS-955) — no permission check here
            dst
                    .setTwinPointerValidatorRuleId(src.getConfig().getTwinPointerValidatorRuleId())
                    .setTargetTwinPointerId(src.getConfig().getTargetTwinPointerId());
            if (mapperContext.hasModeButNot(TwinPointerMode.FaceWidget2TwinPointerMode.HIDE)) {
                faceService.loadTargetTwinPointers(src);
                twinPointerRestDTOMapper.postpone(src.getConfig().getTargetTwinPointer(), mapperContext.forkOnPoint(TwinPointerMode.FaceWidget2TwinPointerMode.SHORT));
            }
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getConfig().getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<PointedFace<E>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceService.loadFace(srcCollection);
        if (mapperContext.hasModeButNot(TwinMode.FaceWidget2TwinMode.HIDE)) {
            faceService.loadTwin(srcCollection);
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerMode.FaceWidget2TwinPointerMode.HIDE))
                faceService.loadTargetTwinPointers(srcCollection);
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                faceService.loadTwinPointerValidatorRules(srcCollection);
        }
    }
}
