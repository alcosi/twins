package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchPredicateSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchPredicateSearchRqV1")
public class TwinSearchPredicateSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinSearchPredicateSearchDTOv1 search;

    @Schema(description = "Sort field. Default: description")
    public TwinSearchPredicateSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
