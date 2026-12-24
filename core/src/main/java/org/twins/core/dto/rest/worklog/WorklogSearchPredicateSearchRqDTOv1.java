package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.WorklogSearchPredicateSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "WorklogSearchPredicateSearchRqV1")
public class WorklogSearchPredicateSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public WorklogSearchPredicateSearchDTOv1 search;

    @Schema(description = "Sort field. Default: searchId")
    public WorklogSearchPredicateSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
