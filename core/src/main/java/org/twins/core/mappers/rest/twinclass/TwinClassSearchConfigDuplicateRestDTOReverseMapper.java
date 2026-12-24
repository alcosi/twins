package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigDuplicateDTOv1, TwinClassSearchConfigDuplicate> {

    @Override
    public void map(TwinClassSearchConfigDuplicateDTOv1 src, TwinClassSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()));
        dst
                .setOriginalEntityId(src.getOriginalTwinClassSearchConfigId());
    }
}
