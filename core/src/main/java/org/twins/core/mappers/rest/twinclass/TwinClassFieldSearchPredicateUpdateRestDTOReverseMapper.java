package org.twins.core.mappers.rest.twinclass;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateUpdate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinClassFieldSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassFieldSearchPredicateUpdateDTOv1, TwinClassFieldSearchPredicateUpdate> {

    @Override
    public void map(TwinClassFieldSearchPredicateUpdateDTOv1 src, TwinClassFieldSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinClassFieldSearchPredicate(new TwinClassFieldSearchPredicateEntity()
                .setId(src.getId())
                .setFieldFinderFeaturerId(src.getFinderFeaturerId())
                .setFieldFinderParams(src.getFinderParams()));
    }
}
