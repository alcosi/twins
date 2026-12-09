package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dto.rest.twin.TwinSearchConfigDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigPredicateDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigSortDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.search.TwinSearchPredicateService;
import org.twins.core.service.search.TwinSearchSortService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class TwinSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinSearchEntity, TwinSearchConfigDTOv1> {
    private final TwinSearchPredicateService twinSearchPredicateService;
    private final TwinSearchSortService twinSearchSortService;

    @Override
    public void map(TwinSearchEntity src, TwinSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setDescription(src.getDescription())
                .setPermissionId(src.getPermissionId())
                .setTwinSearchAliasId(src.getTwinSearchAliasId())
                .setForceSorting(src.getForceSorting())
                .setHeadTwinSearchId(src.getHeadTwinSearchId())
                .setExecutorFeaturerId(src.getTwinSearchExecutorFeaturerId())
                .setExecutorParams(src.getTwinSearchExecutorParams())
                .setCreatedAt(src.getCreatedAt() != null ? src.getCreatedAt().toLocalDateTime() : null);
        if (src.getSearchPredicateKit() != null) {
            dst.setPredicates(src.getSearchPredicateKit().getList().stream()
                    .map(p -> new TwinSearchConfigPredicateDTOv1()
                            .setFinderFeaturerId(p.getTwinFinderFeaturerId())
                            .setFinderParams(p.getTwinFinderParams())
                            .setDescription(p.getDescription()))
                    .toList());
        }
        if (src.getSortKit() != null) {
            dst.setSorts(src.getSortKit().getList().stream()
                    .map(s -> new TwinSearchConfigSortDTOv1()
                            .setTwinClassFieldId(s.getTwinClassFieldId())
                            .setDirection(s.getDirection() == org.hibernate.query.SortDirection.DESCENDING ? SortDirection.DESC : SortDirection.ASC))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        twinSearchPredicateService.loadPredicates(srcCollection);
        twinSearchSortService.loadSorts(srcCollection);
    }

    @Override
    public String getObjectCacheId(TwinSearchEntity src) {
        return src.getId().toString();
    }
}
