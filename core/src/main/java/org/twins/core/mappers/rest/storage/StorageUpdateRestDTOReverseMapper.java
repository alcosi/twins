package org.twins.core.mappers.rest.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.resource.StorageUpdate;
import org.twins.core.dto.rest.storage.StorageUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class StorageUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<StorageUpdateDTOv1, StorageUpdate> {

    @Override
    public void map(StorageUpdateDTOv1 src, StorageUpdate dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setDescription(src.getDescription())
                .setStoragerParams(src.getStoragerParams() != null ? new HashMap<>(src.getStoragerParams()) : null);
    }
}
