package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinclass.TwinClassSearchConfigDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinClassSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigDuplicateDTOv1, TwinClassSearchConfigDuplicate> {

    @Override
    public void map(TwinClassSearchConfigDuplicateDTOv1 src, TwinClassSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
