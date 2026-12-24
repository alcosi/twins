package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateDuplicate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchPredicateDuplicateDTOv1, TwinStatusSearchPredicateDuplicate> {

    @Override
    public void map(TwinStatusSearchPredicateDuplicateDTOv1 src, TwinStatusSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalTwinStatusSearchPredicateId())
                .setNewParentEntityId(src.getNewTwinStatusSearchConfigId());
    }
}
