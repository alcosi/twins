package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigUpdate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigUpdateDTOv1, TwinClassSearchConfigUpdate> {

    @Override
    public void map(TwinClassSearchConfigUpdateDTOv1 src, TwinClassSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassSearchConfig(new TwinClassSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setClassSorterFeaturerId(src.getSorterFeaturerId())
                .setClassSorterParams(src.getSorterParams()));
    }
}
