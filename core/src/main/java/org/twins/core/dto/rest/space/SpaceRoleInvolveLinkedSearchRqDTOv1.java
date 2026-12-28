package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.SpaceRoleInvolveLinkedSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "SpaceRoleInvolveLinkedSearchRqV1")
public class SpaceRoleInvolveLinkedSearchRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public SpaceRoleInvolveLinkedSearchDTOv1 search;

    @Schema(description = "Sort field. Default: createdAt")
    public SpaceRoleInvolveLinkedSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
