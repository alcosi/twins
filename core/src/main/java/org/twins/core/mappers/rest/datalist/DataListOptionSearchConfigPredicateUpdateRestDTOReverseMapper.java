package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateUpdate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigPredicateUpdateDTOv1, DataListOptionSearchPredicateUpdate> {

    @Override
    public void map(DataListOptionSearchConfigPredicateUpdateDTOv1 src, DataListOptionSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setFinderFeaturerId(src.getFinderFeaturerId())
                .setFinderParams(src.getFinderParams() != null ? new HashMap<>(src.getFinderParams()) : null);
    }
}
