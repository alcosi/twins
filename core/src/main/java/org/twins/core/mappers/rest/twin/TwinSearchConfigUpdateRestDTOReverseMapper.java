package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.searchconfig.TwinSearchConfigUpdate;
import org.twins.core.dto.rest.twin.TwinSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigUpdateDTOv1, TwinSearchConfigUpdate> {

    @Override
    public void map(TwinSearchConfigUpdateDTOv1 src, TwinSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchConfig(new TwinSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setDescription(src.getDescription())
                .setPermissionId(src.getPermissionId())
                .setTwinSearchAliasId(src.getTwinSearchAliasId())
                .setForceSorting(src.getForceSorting())
                .setHeadTwinSearchId(src.getHeadTwinSearchId())
                .setTwinSearchExecutorFeaturerId(src.getTwinSearchExecutorFeaturerId())
                .setTwinSearchExecutorParams(src.getTwinSearchExecutorParams()));
    }
}
