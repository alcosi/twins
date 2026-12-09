package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchConfigSortField;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigSearchRqV1")
public class TwinSearchConfigSearchRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public TwinSearchConfigSearchDTOv1 search;

    @Schema(description = "Sort field. Default: name")
    public TwinSearchConfigSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
