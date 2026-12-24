package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchAliasSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchAliasSearchRqV1")
public class TwinSearchAliasSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinSearchAliasSearchDTOv1 search;

    @Schema(description = "Sort field. Default: alias")
    public TwinSearchAliasSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
