package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.dto.rest.twin.TwinSearchSortDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.TwinSearchSortMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = TwinSearchSortMode.class)
public class TwinSearchSortRestDTOMapper extends RestSimpleDTOMapper<TwinSearchSortEntity, TwinSearchSortDTOv1> {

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
    }
}
