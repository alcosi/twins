package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateUpdate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchPredicateUpdateDTOv1, DataListOptionSearchPredicateUpdate> {

    @Override
    public void map(DataListOptionSearchPredicateUpdateDTOv1 src, DataListOptionSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setDataListOptionSearchPredicate(new DataListOptionSearchPredicateEntity()
                .setId(src.getId())
                .setOptionFinderFeaturerId(src.getFinderFeaturerId())
                .setOptionFinderParams(src.getFinderParams()));
    }
}
