package org.twins.core.mappers.rest.datalist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.datalist.DataListOptionSearchPredicateService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class DataListOptionSearchConfigRestDTOMapper extends RestSimpleDTOMapper<DataListOptionSearchEntity, DataListOptionSearchConfigDTOv1> {
    private final DataListOptionSearchPredicateService dataListOptionSearchPredicateService;

    @Override
    public void map(DataListOptionSearchEntity src, DataListOptionSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getOptionSorterFeaturerId())
                .setSorterParams(src.getOptionSorterParams());
        if (src.getPredicateKit() != null) {
            dst.setPredicates(src.getPredicateKit().getList().stream()
                    .map(p -> new DataListOptionSearchConfigPredicateDTOv1()
                            .setId(p.getId())
                            .setSearchId(p.getDataListOptionSearchId())
                            .setFinderFeaturerId(p.getOptionFinderFeaturerId())
                            .setFinderParams(p.getOptionFinderParams()))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<DataListOptionSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        dataListOptionSearchPredicateService.loadPredicates(srcCollection);
    }

    @Override
    public String getObjectCacheId(DataListOptionSearchEntity src) {
        return src.getId().toString();
    }
}
