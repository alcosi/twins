package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twin.TwinSearchConfigDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigDuplicateDTOv1, TwinSearchConfigDuplicate> {

    @Override
    public void map(TwinSearchConfigDuplicateDTOv1 src, TwinSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
