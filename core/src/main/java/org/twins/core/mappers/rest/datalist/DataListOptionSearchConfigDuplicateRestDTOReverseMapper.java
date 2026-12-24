package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigDuplicate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigDuplicateDTOv1, DataListOptionSearchConfigDuplicate> {

    @Override
    public void map(DataListOptionSearchConfigDuplicateDTOv1 src, DataListOptionSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()));
        dst
                .setOriginalEntityId(src.getOriginalDataListOptionSearchConfigId());
    }
}
