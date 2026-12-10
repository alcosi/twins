package org.twins.core.mappers.rest.worklog;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.dto.rest.worklog.WorklogSearchDTOv1;
import org.twins.core.mappers.rest.DataDateRangeDTOReverseMapper;
import org.twins.core.mappers.rest.DataTimeRangeDTOReverseMapper;
import org.twins.core.mappers.rest.IntegerRangeDTOReverseMapper;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@AllArgsConstructor
public class WorklogSearchDTOReverseMapper extends RestSimpleDTOMapper<WorklogSearchDTOv1, WorklogSearch> {
    private final DataTimeRangeDTOReverseMapper dataTimeRangeDTOReverseMapper;
    private final DataDateRangeDTOReverseMapper dataDateRangeDTOReverseMapper;
    private final IntegerRangeDTOReverseMapper integerRangeDTOReverseMapper;

    @Override
    public void map(WorklogSearchDTOv1 src, WorklogSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setTwinIdList(src.getTwinIdList())
                .setTwinIdExcludeList(src.getTwinIdExcludeList())
                .setUserIdList(src.getUserIdList())
                .setUserIdExcludeList(src.getUserIdExcludeList())
                .setAuthorUserIdList(src.getAuthorUserIdList())
                .setAuthorUserIdExcludeList(src.getAuthorUserIdExcludeList())
                .setDescriptionLikeList(src.getDescriptionLikeList())
                .setDescriptionNotLikeList(src.getDescriptionNotLikeList())
                .setLoggedAt(dataDateRangeDTOReverseMapper.convert(src.getLoggedAt()))
                .setChangedAt(dataTimeRangeDTOReverseMapper.convert(src.getChangedAt()))
                .setMinutesSpent(integerRangeDTOReverseMapper.convert(src.getMinutesSpent()));
    }
}
