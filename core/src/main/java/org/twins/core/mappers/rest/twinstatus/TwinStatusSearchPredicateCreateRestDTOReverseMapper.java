package org.twins.core.mappers.rest.twinstatus;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateCreate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinStatusSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchPredicateCreateDTOv1, TwinStatusSearchPredicateCreate> {

    @Override
    public void map(TwinStatusSearchPredicateCreateDTOv1 src, TwinStatusSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinStatusSearchPredicate(new TwinStatusSearchPredicateEntity()
                .setTwinStatusSearchId(src.getSearchId())
                .setStatusFinderFeaturerId(src.getFinderFeaturerId())
                .setStatusFinderParams(src.getFinderParams()));
    }
}
