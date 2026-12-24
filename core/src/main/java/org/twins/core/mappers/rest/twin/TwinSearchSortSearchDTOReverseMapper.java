package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.TwinSearchSortSearch;
import org.twins.core.dto.rest.twin.TwinSearchSortSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class TwinSearchSortSearchDTOReverseMapper extends RestSimpleDTOMapper<TwinSearchSortSearchDTOv1, TwinSearchSortSearch> {

    @Override
    public void map(TwinSearchSortSearchDTOv1 src, TwinSearchSortSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setTwinClassFieldIdList(src.getTwinClassFieldIdList())
                .setTwinClassFieldIdExcludeList(src.getTwinClassFieldIdExcludeList());
    }
}
