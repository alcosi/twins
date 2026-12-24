package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigDuplicate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigDuplicateDTOv1, TwinStatusSearchConfigDuplicate> {

    @Override
    public void map(TwinStatusSearchConfigDuplicateDTOv1 src, TwinStatusSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()));
        dst
                .setOriginalEntityId(src.getOriginalTwinStatusSearchConfigId());
    }
}
