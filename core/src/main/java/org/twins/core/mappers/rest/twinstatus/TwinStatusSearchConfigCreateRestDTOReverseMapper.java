package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigCreate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigCreateDTOv1, TwinStatusSearchConfigCreate> {

    @Override
    public void map(TwinStatusSearchConfigCreateDTOv1 src, TwinStatusSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinStatusSearchConfig(new TwinStatusSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setStatusSorterFeaturerId(src.getSorterFeaturerId())
                .setStatusSorterParams(src.getSorterParams()));
    }
}
