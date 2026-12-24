package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "WorklogSearchConfigViewRsV1")
public class WorklogSearchConfigViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - worklog search config")
    public WorklogSearchConfigDTOv1 worklogSearchConfig;
}
