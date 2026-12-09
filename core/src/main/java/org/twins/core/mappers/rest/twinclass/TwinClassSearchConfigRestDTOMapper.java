package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.twinclass.TwinClassSearchPredicateService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class TwinClassSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinClassSearchEntity, TwinClassSearchConfigDTOv1> {
    private final TwinClassSearchPredicateService twinClassSearchPredicateService;

    @Override
    public void map(TwinClassSearchEntity src, TwinClassSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getClassSorterFeaturerId())
                .setSorterParams(src.getClassSorterParams());
        if (src.getPredicateKit() != null) {
            dst.setPredicates(src.getPredicateKit().getList().stream()
                    .map(p -> new TwinClassSearchConfigPredicateDTOv1()
                            .setId(p.getId())
                            .setSearchId(p.getTwinClassSearchId())
                            .setFinderFeaturerId(p.getClassFinderFeaturerId())
                            .setFinderParams(p.getClassFinderParams()))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinClassSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        twinClassSearchPredicateService.loadPredicates(srcCollection);
    }

    @Override
    public String getObjectCacheId(TwinClassSearchEntity src) {
        return src.getId().toString();
    }
}
