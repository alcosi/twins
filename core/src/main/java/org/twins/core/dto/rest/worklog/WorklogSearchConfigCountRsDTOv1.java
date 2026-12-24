package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "WorklogSearchConfigCountRsV1")
public class WorklogSearchConfigCountRsDTOv1 extends Response {
    @Schema(description = "worklog search configs count matching the search")
    public Long count;
}
