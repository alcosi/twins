package org.twins.core.mappers.rest;

import org.cambium.common.date.DataDateRange;
import org.springframework.stereotype.Component;
import org.twins.core.dto.rest.DataDateRangeDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class DataDateRangeDTOReverseMapper extends RestSimpleDTOMapper<DataDateRangeDTOv1, DataDateRange> {
    @Override
    public void map(DataDateRangeDTOv1 src, DataDateRange dst, MapperContext mapperContext) {
        dst
                .setFrom(src.getFrom())
                .setTo(src.getTo());
    }
}
