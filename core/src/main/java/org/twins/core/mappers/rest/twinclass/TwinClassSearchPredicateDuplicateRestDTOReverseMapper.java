package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchPredicateDuplicateDTOv1, TwinClassSearchPredicateDuplicate> {

    @Override
    public void map(TwinClassSearchPredicateDuplicateDTOv1 src, TwinClassSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalTwinClassSearchPredicateId())
                .setNewParentEntityId(src.getNewTwinClassSearchConfigId());
    }
}
