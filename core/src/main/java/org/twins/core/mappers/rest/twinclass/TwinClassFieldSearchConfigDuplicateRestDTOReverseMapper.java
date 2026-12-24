package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchConfigDuplicateDTOv1, TwinClassFieldSearchConfigDuplicate> {

    @Override
    public void map(TwinClassFieldSearchConfigDuplicateDTOv1 src, TwinClassFieldSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()));
        dst
                .setOriginalEntityId(src.getOriginalTwinClassFieldSearchConfigId());
    }
}
