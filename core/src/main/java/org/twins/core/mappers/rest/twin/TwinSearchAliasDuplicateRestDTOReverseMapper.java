package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchAliasDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchAliasDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchAliasDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchAliasDuplicateDTOv1, TwinSearchAliasDuplicate> {

    @Override
    public void map(TwinSearchAliasDuplicateDTOv1 src, TwinSearchAliasDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalTwinSearchAliasId())
                .setNewKey(src.getNewAlias());
    }
}
