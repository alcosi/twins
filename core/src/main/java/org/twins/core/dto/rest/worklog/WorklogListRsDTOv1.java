package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@Schema(name = "WorklogListRsV1")
public class WorklogListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "worklog data")
    public List<WorklogDTOv1> worklogs;
}
