package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigUpdate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class TwinStatusSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigUpdateDTOv1, TwinStatusSearchConfigUpdate> {

    @Override
    public void map(TwinStatusSearchConfigUpdateDTOv1 src, TwinStatusSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
