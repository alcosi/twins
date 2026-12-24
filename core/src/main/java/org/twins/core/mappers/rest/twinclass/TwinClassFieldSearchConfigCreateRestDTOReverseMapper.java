package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigCreate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchConfigCreateDTOv1, TwinClassFieldSearchConfigCreate> {

    @Override
    public void map(TwinClassFieldSearchConfigCreateDTOv1 src, TwinClassFieldSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassFieldSearchConfig(new TwinClassFieldSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setFieldSorterFeaturerId(src.getSorterFeaturerId())
                .setFieldSorterParams(src.getSorterParams()));
    }
}
