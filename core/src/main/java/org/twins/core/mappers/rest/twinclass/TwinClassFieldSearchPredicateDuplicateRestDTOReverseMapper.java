package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateDuplicateDTOv1, TwinClassFieldSearchPredicateDuplicate> {

    @Override
    public void map(TwinClassFieldSearchPredicateDuplicateDTOv1 src, TwinClassFieldSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalTwinClassFieldSearchPredicateId())
                .setNewParentEntityId(src.getNewTwinClassFieldSearchConfigId());
    }
}
