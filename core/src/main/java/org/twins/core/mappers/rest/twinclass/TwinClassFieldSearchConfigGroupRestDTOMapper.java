package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.TwinClassFieldSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinClassFieldSearchEntity, TwinClassFieldSearchConfigGroupField>, TwinClassFieldSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<TwinClassFieldSearchEntity, TwinClassFieldSearchConfigGroupField> src, TwinClassFieldSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(TwinClassFieldSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(TwinClassFieldSearchConfigGroupField.sorterFeaturerId))
            dst.setSorterFeaturerId(entity.getFieldSorterFeaturerId());
    }
}
