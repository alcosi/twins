package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigCreate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigCreateDTOv1, DataListOptionSearchConfigCreate> {

    @Override
    public void map(DataListOptionSearchConfigCreateDTOv1 src, DataListOptionSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setDataListOptionSearchConfig(new DataListOptionSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setOptionSorterFeaturerId(src.getSorterFeaturerId())
                .setOptionSorterParams(src.getSorterParams()));
    }
}
