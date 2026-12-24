package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigUpdate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigUpdateDTOv1, DataListOptionSearchConfigUpdate> {

    @Override
    public void map(DataListOptionSearchConfigUpdateDTOv1 src, DataListOptionSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setDataListOptionSearchConfig(new DataListOptionSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setOptionSorterFeaturerId(src.getSorterFeaturerId())
                .setOptionSorterParams(src.getSorterParams()));
    }
}
