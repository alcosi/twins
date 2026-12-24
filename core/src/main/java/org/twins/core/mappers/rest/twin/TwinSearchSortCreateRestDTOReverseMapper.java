package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.searchconfig.TwinSearchSortCreate;
import org.twins.core.dto.rest.twin.TwinSearchSortCreateDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchSortCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchSortCreateDTOv1, TwinSearchSortCreate> {

    @Override
    public void map(TwinSearchSortCreateDTOv1 src, TwinSearchSortCreate dst, MapperContext mapperContext) throws Exception {
        dst.setTwinSearchSort(new TwinSearchSortEntity()
                .setTwinSearchId(src.getSearchId())
                .setOrder(src.getOrder())
                .setTwinClassFieldId(src.getTwinClassFieldId())
                .setDirection(src.getDirection() == null ? null : (src.getDirection() == SortDirection.DESC ? org.hibernate.query.SortDirection.DESCENDING : org.hibernate.query.SortDirection.ASCENDING)));
    }
}
