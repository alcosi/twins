package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "WorklogSearchConfigCountRqV1")
public class WorklogSearchConfigCountRqDTOv1 extends Request {
    @Schema(description = "search params")
    public WorklogSearchConfigSearchDTOv1 search;
}
