package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigPredicateRestDTOMapper extends RestSimpleDTOMapper<DataListOptionSearchPredicateEntity, DataListOptionSearchConfigPredicateDTOv1> {

    @Override
    public void map(DataListOptionSearchPredicateEntity src, DataListOptionSearchConfigPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setSearchId(src.getDataListOptionSearchId())
                .setFinderFeaturerId(src.getOptionFinderFeaturerId())
                .setFinderParams(src.getOptionFinderParams());
    }

    @Override
    public String getObjectCacheId(DataListOptionSearchPredicateEntity src) {
        return src.getId().toString();
    }
}
