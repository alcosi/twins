package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "WorklogSearchPredicateDuplicateV1")
public class WorklogSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original worklog search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalWorklogSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another worklog search config. Default: the worklog search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newWorklogSearchConfigId;
}
