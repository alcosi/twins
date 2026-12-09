package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.twinclass.TwinClassSearchConfigCreate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class TwinClassSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<TwinClassSearchConfigCreateDTOv1, TwinClassSearchConfigCreate> {

    @Override
    public void map(TwinClassSearchConfigCreateDTOv1 src, TwinClassSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
