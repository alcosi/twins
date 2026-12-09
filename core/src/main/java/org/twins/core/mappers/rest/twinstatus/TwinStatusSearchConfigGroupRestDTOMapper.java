package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.TwinStatusSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinStatusSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinStatusSearchEntity, TwinStatusSearchConfigGroupField>, TwinStatusSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<TwinStatusSearchEntity, TwinStatusSearchConfigGroupField> src, TwinStatusSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(TwinStatusSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(TwinStatusSearchConfigGroupField.sorterFeaturerId))
            dst.setSorterFeaturerId(entity.getStatusSorterFeaturerId());
    }
}
