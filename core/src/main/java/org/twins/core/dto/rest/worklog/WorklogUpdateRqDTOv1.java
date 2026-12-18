package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "WorklogUpdateRqV1")
public class WorklogUpdateRqDTOv1 extends Request {
    @Valid
    @NotEmpty
    @Schema(description = "worklogs to update")
    public List<WorklogUpdateDTOv1> worklogs;
}
