package org.twins.core.mappers.rest.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.resource.StorageCreate;
import org.twins.core.dto.rest.storage.StorageCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class StorageCreateRestDTOReverseMapper extends RestSimpleDTOMapper<StorageCreateDTOv1, StorageCreate> {

    @Override
    public void map(StorageCreateDTOv1 src, StorageCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setDescription(src.getDescription())
                .setStoragerFeaturerId(src.getStoragerFeaturerId())
                .setStoragerParams(src.getStoragerParams() != null ? new HashMap<>(src.getStoragerParams()) : null);
    }
}
