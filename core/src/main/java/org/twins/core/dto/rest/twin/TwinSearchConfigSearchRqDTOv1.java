package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchConfigSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchConfigSearchRqV1")
public class TwinSearchConfigSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinSearchConfigSearchDTOv1 search;

    @Schema(description = "Sort field. Default: name")
    public TwinSearchConfigSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
