package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateGroupDTOv1;
import org.twins.core.enums.sort.DataListOptionSearchPredicateGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigPredicateGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<DataListOptionSearchPredicateEntity, DataListOptionSearchPredicateGroupField>, DataListOptionSearchConfigPredicateGroupDTOv1> {

    @Override
    public void map(GroupResult<DataListOptionSearchPredicateEntity, DataListOptionSearchPredicateGroupField> src, DataListOptionSearchConfigPredicateGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(DataListOptionSearchPredicateGroupField.searchId))
            dst.setSearchId(entity.getDataListOptionSearchId());
        if (src.getGroupFields().contains(DataListOptionSearchPredicateGroupField.finderFeaturerId))
            dst.setFinderFeaturerId(entity.getOptionFinderFeaturerId());
    }
}
