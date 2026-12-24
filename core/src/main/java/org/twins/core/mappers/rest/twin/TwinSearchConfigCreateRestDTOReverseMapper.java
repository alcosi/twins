package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.searchconfig.TwinSearchConfigCreate;
import org.twins.core.dto.rest.twin.TwinSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigCreateDTOv1, TwinSearchConfigCreate> {

    @Override
    public void map(TwinSearchConfigCreateDTOv1 src, TwinSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchConfig(new TwinSearchEntity()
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
