package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigCreate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigCreateDTOv1, TwinClassSearchConfigCreate> {

    @Override
    public void map(TwinClassSearchConfigCreateDTOv1 src, TwinClassSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassSearchConfig(new TwinClassSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setClassSorterFeaturerId(src.getSorterFeaturerId())
                .setClassSorterParams(src.getSorterParams()));
    }
}
