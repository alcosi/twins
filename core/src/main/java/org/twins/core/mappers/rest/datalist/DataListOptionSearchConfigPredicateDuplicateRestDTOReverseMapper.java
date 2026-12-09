package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateDuplicate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigPredicateDuplicateDTOv1, DataListOptionSearchPredicateDuplicate> {

    @Override
    public void map(DataListOptionSearchConfigPredicateDuplicateDTOv1 src, DataListOptionSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalPredicateId(src.getOriginalPredicateId())
                .setTargetSearchId(src.getTargetSearchId());
    }
}
