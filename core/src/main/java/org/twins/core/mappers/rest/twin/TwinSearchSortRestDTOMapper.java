package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.dto.rest.twin.TwinSearchSortDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassFieldMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchSortMode;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.service.search.TwinSearchSortService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinSearchSortMode.class)
public class TwinSearchSortRestDTOMapper extends RestSimpleDTOMapper<TwinSearchSortEntity, TwinSearchSortDTOv1> {
    private final TwinSearchSortService twinSearchSortService;

    @Lazy
    @MapperModePointerBinding(modes = TwinSearchConfigMode.TwinSearchSort2TwinSearchMode.class)
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;

    @MapperModePointerBinding(modes = TwinClassFieldMode.TwinSearchSort2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;

    @Override
    public void map(TwinSearchSortEntity src, TwinSearchSortDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinSearchSortMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getTwinSearchId())
                        .setOrder(src.getOrder())
                        .setTwinClassFieldId(src.getTwinClassFieldId())
                        .setDirection(src.getDirection() == null ? null : (src.getDirection() == org.hibernate.query.SortDirection.DESCENDING ? SortDirection.DESC : SortDirection.ASC));
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getTwinSearchId());
        }
        if (mapperContext.hasModeButNot(TwinSearchConfigMode.TwinSearchSort2TwinSearchMode.HIDE) && src.getTwinSearchId() != null) {
            twinSearchSortService.loadSearch(src);
            twinSearchConfigRestDTOMapper.postpone(src.getSearch(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinSearchConfigMode.TwinSearchSort2TwinSearchMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(TwinClassFieldMode.TwinSearchSort2TwinClassFieldMode.HIDE) && src.getTwinClassFieldId() != null) {
            twinSearchSortService.loadTwinClassField(src);
            twinClassFieldRestDTOMapper.postpone(src.getTwinClassField(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinClassFieldMode.TwinSearchSort2TwinClassFieldMode.SHORT)));
        }
    }
}
