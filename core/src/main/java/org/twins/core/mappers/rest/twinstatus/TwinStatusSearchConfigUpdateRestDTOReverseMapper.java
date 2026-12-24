package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigUpdate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigUpdateDTOv1, TwinStatusSearchConfigUpdate> {

    @Override
    public void map(TwinStatusSearchConfigUpdateDTOv1 src, TwinStatusSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinStatusSearchConfig(new TwinStatusSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setStatusSorterFeaturerId(src.getSorterFeaturerId())
                .setStatusSorterParams(src.getSorterParams()));
    }
}
