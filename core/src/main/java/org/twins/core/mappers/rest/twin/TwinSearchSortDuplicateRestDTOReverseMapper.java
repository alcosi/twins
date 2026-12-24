package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchSortDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchSortDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchSortDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchSortDuplicateDTOv1, TwinSearchSortDuplicate> {

    @Override
    public void map(TwinSearchSortDuplicateDTOv1 src, TwinSearchSortDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalTwinSearchSortId())
                .setNewParentEntityId(src.getNewTwinSearchConfigId());
    }
}
