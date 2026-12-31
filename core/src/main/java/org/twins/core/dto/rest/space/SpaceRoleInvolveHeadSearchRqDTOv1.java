package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.SpaceRoleInvolveHeadSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "SpaceRoleInvolveHeadSearchRqV1")
public class SpaceRoleInvolveHeadSearchRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public SpaceRoleInvolveHeadSearchDTOv1 search;

    @Schema(description = "Sort field. Default: createdAt")
    public SpaceRoleInvolveHeadSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
