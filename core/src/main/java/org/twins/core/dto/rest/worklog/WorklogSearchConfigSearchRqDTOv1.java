package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.WorklogSearchConfigSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "WorklogSearchConfigSearchRqV1")
public class WorklogSearchConfigSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public WorklogSearchConfigSearchDTOv1 search;

    @Schema(description = "Sort field. Default: name")
    public WorklogSearchConfigSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
