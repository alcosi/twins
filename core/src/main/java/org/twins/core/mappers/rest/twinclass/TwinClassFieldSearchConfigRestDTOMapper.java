package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinClassFieldSearchEntity, TwinClassFieldSearchConfigDTOv1> {
    private final TwinClassFieldSearchPredicateService twinClassFieldSearchPredicateService;

    @Override
    public void map(TwinClassFieldSearchEntity src, TwinClassFieldSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getFieldSorterFeaturerId())
                .setSorterParams(src.getFieldSorterParams());
        if (src.getPredicateKit() != null) {
            dst.setPredicates(src.getPredicateKit().getList().stream()
                    .map(p -> new TwinClassFieldSearchConfigPredicateDTOv1()
                            .setId(p.getId())
                            .setSearchId(p.getTwinClassFieldSearchId())
                            .setFinderFeaturerId(p.getFieldFinderFeaturerId())
                            .setFinderParams(p.getFieldFinderParams()))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinClassFieldSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        twinClassFieldSearchPredicateService.loadPredicates(srcCollection);
    }

    @Override
    public String getObjectCacheId(TwinClassFieldSearchEntity src) {
        return src.getId().toString();
    }
}
