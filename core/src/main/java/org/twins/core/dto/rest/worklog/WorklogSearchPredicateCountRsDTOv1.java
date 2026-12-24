package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "WorklogSearchPredicateCountRsV1")
public class WorklogSearchPredicateCountRsDTOv1 extends Response {
    @Schema(description = "worklog search predicates count matching the search")
    public Long count;
}
