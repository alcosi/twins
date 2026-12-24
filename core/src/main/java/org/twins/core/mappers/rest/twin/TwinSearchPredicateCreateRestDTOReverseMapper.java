package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinSearchPredicateCreate;
import org.twins.core.dto.rest.twin.TwinSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchPredicateCreateDTOv1, TwinSearchPredicateCreate> {

    @Override
    public void map(TwinSearchPredicateCreateDTOv1 src, TwinSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchPredicate(new TwinSearchPredicateEntity()
                .setTwinSearchId(src.getSearchId())
                .setDescription(src.getDescription())
                .setTwinFinderFeaturerId(src.getFinderFeaturerId())
                .setTwinFinderParams(src.getFinderParams()));
    }
}
