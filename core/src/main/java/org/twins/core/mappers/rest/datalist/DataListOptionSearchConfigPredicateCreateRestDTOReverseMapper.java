package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateCreate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigPredicateCreateDTOv1, DataListOptionSearchPredicateCreate> {

    @Override
    public void map(DataListOptionSearchConfigPredicateCreateDTOv1 src, DataListOptionSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setSearchId(src.getSearchId())
                .setFinderFeaturerId(src.getFinderFeaturerId())
                .setFinderParams(src.getFinderParams() != null ? new HashMap<>(src.getFinderParams()) : null);
    }
}
