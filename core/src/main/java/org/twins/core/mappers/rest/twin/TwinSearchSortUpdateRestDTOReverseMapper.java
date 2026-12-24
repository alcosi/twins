package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.searchconfig.TwinSearchSortUpdate;
import org.twins.core.dto.rest.twin.TwinSearchSortUpdateDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchSortUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchSortUpdateDTOv1, TwinSearchSortUpdate> {

    @Override
    public void map(TwinSearchSortUpdateDTOv1 src, TwinSearchSortUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchSort(new TwinSearchSortEntity()
                .setId(src.getId())
                .setOrder(src.getOrder())
                .setTwinClassFieldId(src.getTwinClassFieldId())
                .setDirection(src.getDirection() == null ? null : (src.getDirection() == SortDirection.DESC ? org.hibernate.query.SortDirection.DESCENDING : org.hibernate.query.SortDirection.ASCENDING)));
    }
}
