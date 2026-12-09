package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.datalist.DataListOptionSearchConfigCreate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigCreateDTOv1, DataListOptionSearchConfigCreate> {

    @Override
    public void map(DataListOptionSearchConfigCreateDTOv1 src, DataListOptionSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
