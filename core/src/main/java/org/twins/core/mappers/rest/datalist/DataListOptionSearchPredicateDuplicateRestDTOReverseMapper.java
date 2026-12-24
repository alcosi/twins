package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateDuplicate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchPredicateDuplicateDTOv1, DataListOptionSearchPredicateDuplicate> {

    @Override
    public void map(DataListOptionSearchPredicateDuplicateDTOv1 src, DataListOptionSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalDataListOptionSearchPredicateId())
                .setNewParentEntityId(src.getNewDataListOptionSearchConfigId());
    }
}
