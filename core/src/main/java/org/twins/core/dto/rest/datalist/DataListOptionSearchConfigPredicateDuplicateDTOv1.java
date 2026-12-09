package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigPredicateDuplicateV1")
public class DataListOptionSearchConfigPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "predicate id to copy", example = DTOExamples.UUID_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID originalPredicateId;

    @Schema(description = "target configured search id (null = same search as the original)", example = DTOExamples.UUID_ID)
    public UUID targetSearchId;
}
