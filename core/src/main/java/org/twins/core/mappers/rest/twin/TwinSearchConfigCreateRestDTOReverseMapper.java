package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twin.TwinSearchConfigCreate;
import org.twins.core.dto.rest.twin.TwinSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class TwinSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchConfigCreateDTOv1, TwinSearchConfigCreate> {

    @Override
    public void map(TwinSearchConfigCreateDTOv1 src, TwinSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setName(src.getName())
                .setDescription(src.getDescription())
                .setPermissionId(src.getPermissionId())
                .setTwinSearchAliasId(src.getTwinSearchAliasId())
                .setForceSorting(src.getForceSorting())
                .setHeadTwinSearchId(src.getHeadTwinSearchId())
                .setExecutorFeaturerId(src.getExecutorFeaturerId())
                .setExecutorParams(src.getExecutorParams() != null ? new HashMap<>(src.getExecutorParams()) : null);
        if (src.getPredicates() != null) {
            dst.setPredicates(src.getPredicates().stream()
                    .map(p -> new TwinSearchConfigCreate.PredicateItem()
                            .setFinderFeaturerId(p.getFinderFeaturerId())
                            .setFinderParams(p.getFinderParams() != null ? new HashMap<>(p.getFinderParams()) : null)
                            .setDescription(p.getDescription()))
                    .toList());
        }
        if (src.getSorts() != null) {
            dst.setSorts(src.getSorts().stream()
                    .map(s -> new TwinSearchConfigCreate.SortItem()
                            .setTwinClassFieldId(s.getTwinClassFieldId())
                            .setDirection(s.getDirection()))
                    .toList());
        }
    }
}
