package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinclass.TwinClassSearchConfigUpdate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class TwinClassSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigUpdateDTOv1, TwinClassSearchConfigUpdate> {

    @Override
    public void map(TwinClassSearchConfigUpdateDTOv1 src, TwinClassSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
