package org.twins.face.mappers.rest.bc;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.bc.FaceBC001Entity;
import org.twins.face.dto.rest.bc.FaceBC001DTOv1;
import org.twins.face.service.bc.FaceBC001Service;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceBC001RestDTOMapper extends RestSimpleDTOMapper<FaceBC001Entity, FaceBC001DTOv1> {

    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FaceBC001Service faceBC001Service;
    protected final FaceBC001ItemRestDTOMapper faceBC001ItemRestDTOMapper;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(FaceBC001Entity src, FaceBC001DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceBC001Service.loadFace(src);
        faceRestDTOMapper.map(src.getFace(), dst, mapperContext);
        var listOfPairs = faceBC001Service.getBC001ItemToTwinPairs(src);
        dst.setItems(faceBC001ItemRestDTOMapper.convertCollection(listOfPairs, mapperContext));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst.setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceBC001Service.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceBC001Entity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceBC001Service.loadFace(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceBC001Service.loadTwinPointerValidatorRules(srcCollection);
    }
}
