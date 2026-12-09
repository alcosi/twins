package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.TwinClassSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinClassSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinClassSearchEntity, TwinClassSearchConfigGroupField>, TwinClassSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<TwinClassSearchEntity, TwinClassSearchConfigGroupField> src, TwinClassSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(TwinClassSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(TwinClassSearchConfigGroupField.sorterFeaturerId))
            dst.setSorterFeaturerId(entity.getClassSorterFeaturerId());
    }
}
