package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinSearchPredicateUpdate;
import org.twins.core.dto.rest.twin.TwinSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchPredicateUpdateDTOv1, TwinSearchPredicateUpdate> {

    @Override
    public void map(TwinSearchPredicateUpdateDTOv1 src, TwinSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchPredicate(new TwinSearchPredicateEntity()
                .setId(src.getId())
                .setDescription(src.getDescription())
                .setTwinFinderFeaturerId(src.getFinderFeaturerId())
                .setTwinFinderParams(src.getFinderParams()));
    }
}
