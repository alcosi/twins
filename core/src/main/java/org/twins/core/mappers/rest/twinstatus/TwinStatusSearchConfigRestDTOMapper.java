package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class TwinStatusSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinStatusSearchEntity, TwinStatusSearchConfigDTOv1> {
    private final TwinStatusSearchPredicateService twinStatusSearchPredicateService;

    @Override
    public void map(TwinStatusSearchEntity src, TwinStatusSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getStatusSorterFeaturerId())
                .setSorterParams(src.getStatusSorterParams());
        if (src.getPredicateKit() != null) {
            dst.setPredicates(src.getPredicateKit().getList().stream()
                    .map(p -> new TwinStatusSearchConfigPredicateDTOv1()
                            .setId(p.getId())
                            .setSearchId(p.getTwinStatusSearchId())
                            .setFinderFeaturerId(p.getStatusFinderFeaturerId())
                            .setFinderParams(p.getStatusFinderParams()))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinStatusSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        twinStatusSearchPredicateService.loadPredicates(srcCollection);
    }

    @Override
    public String getObjectCacheId(TwinStatusSearchEntity src) {
        return src.getId().toString();
    }
}
