package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;

@Component
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinClassFieldSearchEntity, TwinClassFieldSearchConfigDTOv1> {
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchPredicateRestDTOMapper twinClassFieldSearchPredicateRestDTOMapper;

    @Override
    public void map(TwinClassFieldSearchEntity src, TwinClassFieldSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setFieldSorterFeaturerId(src.getFieldSorterFeaturerId())
                .setFieldSorterParams(src.getFieldSorterParams());
        // predicates stay per-element: postponed searches are few per request (widget configs), one indexed query each
        dst.setPredicates(twinClassFieldSearchPredicateRestDTOMapper.convertCollection(twinClassFieldSearchConfigService.getPredicates(src), mapperContext));
    }
}
