package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassFieldSearchPredicateSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassFieldSearchPredicateSearchRqV1")
public class TwinClassFieldSearchPredicateSearchRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinClassFieldSearchPredicateSearchDTOv1 search;

    @Schema(description = "Sort field. Default: searchId")
    public TwinClassFieldSearchPredicateSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
