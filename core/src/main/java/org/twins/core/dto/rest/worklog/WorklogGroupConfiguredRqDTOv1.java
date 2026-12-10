package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupConfiguredRqDTOv1;
import org.twins.core.enums.sort.WorklogGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "WorklogGroupConfiguredRqV1")
public class WorklogGroupConfiguredRqDTOv1 extends GroupConfiguredRqDTOv1 {
    @Schema(description = "search narrowing")
    public WorklogSearchDTOv1 narrow;

    @Size(max = 3)
    @Schema(description = "Group by fields")
    public Set<WorklogGroupField> groupFields;
}
