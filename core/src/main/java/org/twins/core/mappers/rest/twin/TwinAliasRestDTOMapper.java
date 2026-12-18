package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dto.rest.twin.TwinAliasDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

/**
 * One row of the {@code aliases} collection of the twin DTO. The rows (archived included) must be loaded
 * into {@link TwinEntity#getTwinAliases()} by {@code TwinAliasService.loadAliases} before the conversion.
 * Both the collection visibility ({@code TwinAliasCollectionMode}) and the archived filter
 * ({@code TwinAliasCollectionFilterArchivedMode}) are applied by the parent mapper
 * ({@code TwinBaseRestDTOMapper}).
 */
@Component
public class TwinAliasRestDTOMapper extends RestSimpleDTOMapper<TwinAliasEntity, TwinAliasDTOv1> {

    @Override
    public void map(TwinAliasEntity src, TwinAliasDTOv1 dst, MapperContext mapperContext) {
        dst
                .type(src.getAliasTypeId())
                .key(src.getAlias())
                .archived(src.isArchived());
    }

    @Override
    public String getObjectCacheId(TwinAliasEntity src) {
        return src.getId() == null ? null : src.getId().toString();
    }
}
