package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigDuplicate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinStatusSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigDuplicateDTOv1, TwinStatusSearchConfigDuplicate> {

    @Override
    public void map(TwinStatusSearchConfigDuplicateDTOv1 src, TwinStatusSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
