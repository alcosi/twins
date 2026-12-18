package org.twins.core.mappers.rest.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.StorageSearch;
import org.twins.core.dto.rest.storage.StorageSearchDTOv1;
import org.twins.core.mappers.rest.DataTimeRangeDTOReverseMapper;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class StorageSearchRestDTOReverseMapper extends RestSimpleDTOMapper<StorageSearchDTOv1, StorageSearch> {
    private final DataTimeRangeDTOReverseMapper dataTimeRangeDTOReverseMapper;

    @Override
    public void map(StorageSearchDTOv1 src, StorageSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setDescriptionLikeList(src.getDescriptionLikeList())
                .setDescriptionNotLikeList(src.getDescriptionNotLikeList())
                .setStoragerFeaturerIdList(src.getStoragerFeaturerIdList())
                .setStoragerFeaturerIdExcludeList(src.getStoragerFeaturerIdExcludeList())
                .setCreatedAt(dataTimeRangeDTOReverseMapper.convert(src.getCreatedAt()))
                .setUpdatedAt(dataTimeRangeDTOReverseMapper.convert(src.getUpdatedAt()));
    }

}
