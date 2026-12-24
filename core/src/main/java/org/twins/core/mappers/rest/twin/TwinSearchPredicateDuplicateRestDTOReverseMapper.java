package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchPredicateDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchPredicateDuplicateDTOv1, TwinSearchPredicateDuplicate> {

    @Override
    public void map(TwinSearchPredicateDuplicateDTOv1 src, TwinSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalTwinSearchPredicateId())
                .setNewParentEntityId(src.getNewTwinSearchConfigId());
    }
}
