package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "WorklogSearchPredicateViewRsV1")
public class WorklogSearchPredicateViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - worklog search predicate")
    public WorklogSearchPredicateDTOv1 worklogSearchPredicate;
}
