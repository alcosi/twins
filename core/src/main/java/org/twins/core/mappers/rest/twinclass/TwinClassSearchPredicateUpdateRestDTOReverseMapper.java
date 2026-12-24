package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateUpdate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchPredicateUpdateDTOv1, TwinClassSearchPredicateUpdate> {

    @Override
    public void map(TwinClassSearchPredicateUpdateDTOv1 src, TwinClassSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassSearchPredicate(new TwinClassSearchPredicateEntity()
                .setId(src.getId())
                .setClassFinderFeaturerId(src.getFinderFeaturerId())
                .setClassFinderParams(src.getFinderParams()));
    }
}
