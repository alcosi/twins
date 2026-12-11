package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@Schema(name = "WorklogViewRsV1")
public class WorklogViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "worklog")
    public WorklogDTOv1 worklog;
}
