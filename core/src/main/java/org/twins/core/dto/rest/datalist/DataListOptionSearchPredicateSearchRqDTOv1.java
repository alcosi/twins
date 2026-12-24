package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionSearchPredicateSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchPredicateSearchRqV1")
public class DataListOptionSearchPredicateSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public DataListOptionSearchPredicateSearchDTOv1 search;

    @Schema(description = "Sort field. Default: searchId")
    public DataListOptionSearchPredicateSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
