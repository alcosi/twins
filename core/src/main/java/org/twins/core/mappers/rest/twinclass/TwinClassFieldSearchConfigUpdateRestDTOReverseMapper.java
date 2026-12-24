package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigUpdate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchConfigUpdateDTOv1, TwinClassFieldSearchConfigUpdate> {

    @Override
    public void map(TwinClassFieldSearchConfigUpdateDTOv1 src, TwinClassFieldSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassFieldSearchConfig(new TwinClassFieldSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setFieldSorterFeaturerId(src.getSorterFeaturerId())
                .setFieldSorterParams(src.getSorterParams()));
    }
}
