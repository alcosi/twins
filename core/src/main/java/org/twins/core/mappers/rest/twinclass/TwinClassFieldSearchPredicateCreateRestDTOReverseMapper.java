package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateCreate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateCreateDTOv1, TwinClassFieldSearchPredicateCreate> {

    @Override
    public void map(TwinClassFieldSearchPredicateCreateDTOv1 src, TwinClassFieldSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassFieldSearchPredicate(new TwinClassFieldSearchPredicateEntity()
                .setTwinClassFieldSearchId(src.getSearchId())
                .setFieldFinderFeaturerId(src.getFinderFeaturerId())
                .setFieldFinderParams(src.getFinderParams()));
    }
}
