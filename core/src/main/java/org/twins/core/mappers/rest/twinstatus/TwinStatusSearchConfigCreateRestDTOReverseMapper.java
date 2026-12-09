package org.twins.core.mappers.rest.twinstatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigCreate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class TwinStatusSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinStatusSearchConfigCreateDTOv1, TwinStatusSearchConfigCreate> {

    @Override
    public void map(TwinStatusSearchConfigCreateDTOv1 src, TwinStatusSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
