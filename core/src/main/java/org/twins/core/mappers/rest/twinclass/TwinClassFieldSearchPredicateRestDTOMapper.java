package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateEntity, TwinClassFieldSearchPredicateDTOv1> {

    @Override
    public void map(TwinClassFieldSearchPredicateEntity src, TwinClassFieldSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setFieldFinderFeaturerId(src.getFieldFinderFeaturerId())
                .setFieldFinderParams(src.getFieldFinderParams());
    }
}
