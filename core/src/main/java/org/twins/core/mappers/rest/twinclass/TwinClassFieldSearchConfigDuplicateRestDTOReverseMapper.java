package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinclass.TwinClassFieldSearchConfigDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchConfigDuplicateDTOv1, TwinClassFieldSearchConfigDuplicate> {

    @Override
    public void map(TwinClassFieldSearchConfigDuplicateDTOv1 src, TwinClassFieldSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
