package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.searchconfig.TwinSearchAliasUpdate;
import org.twins.core.dto.rest.twin.TwinSearchAliasUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchAliasUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchAliasUpdateDTOv1, TwinSearchAliasUpdate> {

    @Override
    public void map(TwinSearchAliasUpdateDTOv1 src, TwinSearchAliasUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchAlias(new TwinSearchAliasEntity()
                .setId(src.getId())
                .setAlias(src.getAlias())
                .setTwinSearchDetectorFeaturerId(src.getTwinSearchDetectorFeaturerId())
                .setTwinSearchDetectorParams(src.getTwinSearchDetectorParams()));
    }
}
