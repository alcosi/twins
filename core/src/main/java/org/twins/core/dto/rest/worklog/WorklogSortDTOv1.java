package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.SortDTOv1;
import org.twins.core.enums.sort.WorklogSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "WorklogSortV1")
public class WorklogSortDTOv1 extends SortDTOv1 {
    @NotNull
    @Schema(description = "Sort field. Default: loggedAt")
    public WorklogSortField sortField;
}
