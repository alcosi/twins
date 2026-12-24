package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchConfigDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigDuplicateDTOv1, TwinSearchConfigDuplicate> {

    @Override
    public void map(TwinSearchConfigDuplicateDTOv1 src, TwinSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()))
                .setDuplicateSorts(!Boolean.FALSE.equals(src.getDuplicateSorts()));
        dst
                .setOriginalEntityId(src.getOriginalTwinSearchConfigId());
    }
}
