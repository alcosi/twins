package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.twin.TwinSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.TwinSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class TwinSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinSearchEntity, TwinSearchConfigGroupField>, TwinSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<TwinSearchEntity, TwinSearchConfigGroupField> src, TwinSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        dst.setCount(src.getCount());
        if (entity == null) {
            return;
        }
        if (src.getGroupFields().contains(TwinSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(TwinSearchConfigGroupField.permissionId))
            dst.setPermissionId(entity.getPermissionId());
        if (src.getGroupFields().contains(TwinSearchConfigGroupField.twinSearchAliasId))
            dst.setTwinSearchAliasId(entity.getTwinSearchAliasId());
        if (src.getGroupFields().contains(TwinSearchConfigGroupField.headTwinSearchId))
            dst.setHeadTwinSearchId(entity.getHeadTwinSearchId());
        if (src.getGroupFields().contains(TwinSearchConfigGroupField.executorFeaturerId))
            dst.setExecutorFeaturerId(entity.getTwinSearchExecutorFeaturerId());
    }
}
