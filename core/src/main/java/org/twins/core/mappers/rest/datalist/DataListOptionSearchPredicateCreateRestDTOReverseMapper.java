package org.twins.core.mappers.rest.datalist;

import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateCreate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataListOptionSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<DataListOptionSearchPredicateCreateDTOv1, DataListOptionSearchPredicateCreate> {

    @Override
    public void map(DataListOptionSearchPredicateCreateDTOv1 src, DataListOptionSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setDataListOptionSearchPredicate(new DataListOptionSearchPredicateEntity()
                .setDataListOptionSearchId(src.getSearchId())
                .setOptionFinderFeaturerId(src.getFinderFeaturerId())
                .setOptionFinderParams(src.getFinderParams()));
    }
}
