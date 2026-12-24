package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateUpdate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchPredicateUpdateDTOv1, TwinStatusSearchPredicateUpdate> {

    @Override
    public void map(TwinStatusSearchPredicateUpdateDTOv1 src, TwinStatusSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinStatusSearchPredicate(new TwinStatusSearchPredicateEntity()
                .setId(src.getId())
                .setStatusFinderFeaturerId(src.getFinderFeaturerId())
                .setStatusFinderParams(src.getFinderParams()));
    }
}
