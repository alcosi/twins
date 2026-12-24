package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchSortSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchSortSearchRqV1")
public class TwinSearchSortSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinSearchSortSearchDTOv1 search;

    @Schema(description = "Sort field. Default: order")
    public TwinSearchSortSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
