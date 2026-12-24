package org.twins.face.mappers.rest.widget.wt009;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt009.FaceWT009Entity;
import org.twins.face.domain.widget.wt009.FaceWT009Config;
import org.twins.face.dto.rest.widget.wt009.FaceWT009DTOv1;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class FaceConfigWT009Mapper extends FaceConfigMapper<FaceWT009Config, FaceWT009DTOv1, FaceWT009Entity> {

    private final FaceConfigRootPointedRestDTOMapper<FaceWT009Entity> faceWidgetRestDTOMapper;
    private final FaceConfigWT009ActionMapper faceConfigWT009ActionMapper;

    @Override
    public void map(FaceWT009Config src, FaceWT009DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        dst.setActions(faceConfigWT009ActionMapper.convertCollection(src.getActions(), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT009Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
    }
}
