package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateCreate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchPredicateCreateDTOv1, TwinClassSearchPredicateCreate> {

    @Override
    public void map(TwinClassSearchPredicateCreateDTOv1 src, TwinClassSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassSearchPredicate(new TwinClassSearchPredicateEntity()
                .setTwinClassSearchId(src.getSearchId())
                .setClassFinderFeaturerId(src.getFinderFeaturerId())
                .setClassFinderParams(src.getFinderParams()));
    }
}
