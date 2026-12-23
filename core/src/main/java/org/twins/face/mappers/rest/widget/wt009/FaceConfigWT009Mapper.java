package org.twins.face.mappers.rest.widget.wt009;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceWidgetRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.face.dao.widget.wt009.FaceWT009Entity;
import org.twins.face.dto.rest.widget.wt009.FaceWT009DTOv1;
import org.twins.face.service.widget.FaceWT009Service;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceConfigWT009Mapper extends RestSimpleDTOMapper<PointedFace<FaceWT009Entity>, FaceWT009DTOv1> {

    private final FaceWidgetRestDTOMapper<FaceWT009Entity> faceWidgetRestDTOMapper;
    private final FaceConfigWT009ActionMapper faceConfigWT009ActionMapper;
    private final FaceWT009Service faceWT009Service;

    @Override
    public void map(PointedFace<FaceWT009Entity> src, FaceWT009DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);

        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) {
            case DETAILED, MANAGED -> {
                faceWT009Service.loadActions(src.getConfig());

                dst
                        .setActions(faceConfigWT009ActionMapper.convertCollection(src.getConfig().getActions()));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<PointedFace<FaceWT009Entity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(srcCollection, mapperContext);
        FaceMode faceMode = mapperContext.getModeOrUse(FaceMode.SHORT);
        if (faceMode == FaceMode.DETAILED || faceMode == FaceMode.MANAGED) {
            faceWT009Service.loadActions(srcCollection.stream().map(PointedFace::getConfig).toList());
        }
    }
}
