package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassFieldSearchConfigMode;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinClassFieldSearchConfigMode.class)
public class TwinClassFieldSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinClassFieldSearchEntity, TwinClassFieldSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinClassFieldSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchPredicateRestDTOMapper twinClassFieldSearchPredicateRestDTOMapper;

    @Override
    public void map(TwinClassFieldSearchEntity src, TwinClassFieldSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinClassFieldSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getFieldSorterFeaturerId())
                        .setSorterParams(src.getFieldSorterParams());
                dst
                        .setFieldSorterFeaturerId(src.getFieldSorterFeaturerId())
                        .setFieldSorterParams(src.getFieldSorterParams());
                // no-op when beforeCollectionConversion has already bulk-loaded the kits (single convert loads its own)
                twinClassFieldSearchConfigService.loadPredicateKit(src);
                dst.setPredicates(twinClassFieldSearchPredicateRestDTOMapper.convertCollection(src.getPredicateKit(), mapperContext));
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getFieldSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinClassFieldSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getFieldSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getFieldSorterFeaturerId(), src.getFieldSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinClassFieldSearch2FeaturerMode.SHORT)));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinClassFieldSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        // one query for the predicates of the whole page instead of one per search
        if (mapperContext.getModeOrUse(TwinClassFieldSearchConfigMode.DETAILED) == TwinClassFieldSearchConfigMode.DETAILED)
            twinClassFieldSearchConfigService.loadPredicateKit(srcCollection);
    }
}
