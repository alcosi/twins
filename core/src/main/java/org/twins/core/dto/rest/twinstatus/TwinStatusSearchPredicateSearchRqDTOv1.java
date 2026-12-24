package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinStatusSearchPredicateSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinStatusSearchPredicateSearchRqV1")
public class TwinStatusSearchPredicateSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinStatusSearchPredicateSearchDTOv1 search;

    @Schema(description = "Sort field. Default: searchId")
    public TwinStatusSearchPredicateSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
