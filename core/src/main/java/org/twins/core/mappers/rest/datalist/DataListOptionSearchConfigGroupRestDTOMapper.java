package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.DataListOptionSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<DataListOptionSearchEntity, DataListOptionSearchConfigGroupField>, DataListOptionSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<DataListOptionSearchEntity, DataListOptionSearchConfigGroupField> src, DataListOptionSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(DataListOptionSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(DataListOptionSearchConfigGroupField.sorterFeaturerId))
            dst.setSorterFeaturerId(entity.getOptionSorterFeaturerId());
    }
}
