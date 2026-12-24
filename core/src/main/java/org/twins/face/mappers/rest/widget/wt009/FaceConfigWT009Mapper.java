package org.twins.face.mappers.rest.widget.wt009;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.mappers.rest.face.FaceConfigPointedMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.widget.wt009.FaceWT009Entity;
import org.twins.face.domain.widget.wt009.FaceWT009Config;
import org.twins.face.dto.rest.widget.wt009.FaceConfigWT009DTOv1;


@Component
@RequiredArgsConstructor
public class FaceConfigWT009Mapper extends FaceConfigPointedMapper<FaceWT009Config, FaceConfigWT009DTOv1, FaceWT009Entity> {
    private final FaceConfigWT009ActionMapper faceConfigWT009ActionMapper;

    @Override
    protected void mapWidget(FaceWT009Config src, FaceConfigWT009DTOv1 dst, MapperContext mapperContext) throws Exception {
        dst.setActions(faceConfigWT009ActionMapper.convertCollection(src.getActions(), mapperContext));
    }
}
