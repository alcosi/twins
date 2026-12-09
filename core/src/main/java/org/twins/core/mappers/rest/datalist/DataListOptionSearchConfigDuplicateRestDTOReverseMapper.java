package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.datalist.DataListOptionSearchConfigDuplicate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchConfigDuplicateDTOv1, DataListOptionSearchConfigDuplicate> {

    @Override
    public void map(DataListOptionSearchConfigDuplicateDTOv1 src, DataListOptionSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
