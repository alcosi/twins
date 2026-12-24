package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.searchconfig.TwinSearchAliasCreate;
import org.twins.core.dto.rest.twin.TwinSearchAliasCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchAliasCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchAliasCreateDTOv1, TwinSearchAliasCreate> {

    @Override
    public void map(TwinSearchAliasCreateDTOv1 src, TwinSearchAliasCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchAlias(new TwinSearchAliasEntity()
                .setAlias(src.getAlias())
                .setTwinSearchDetectorFeaturerId(src.getTwinSearchDetectorFeaturerId())
                .setTwinSearchDetectorParams(src.getTwinSearchDetectorParams()));
    }
}
