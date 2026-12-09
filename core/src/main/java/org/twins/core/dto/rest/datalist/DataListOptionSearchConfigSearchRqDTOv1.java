package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionSearchConfigSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchConfigSearchRqV1")
public class DataListOptionSearchConfigSearchRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public DataListOptionSearchConfigSearchDTOv1 search;

    @Schema(description = "Sort field. Default: name")
    public DataListOptionSearchConfigSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
