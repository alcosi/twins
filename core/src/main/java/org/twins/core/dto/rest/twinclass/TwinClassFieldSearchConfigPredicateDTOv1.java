package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigPredicateV1")
public class TwinClassFieldSearchConfigPredicateDTOv1 {
    @Schema(description = "predicate id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "parent configured search id", example = DTOExamples.UUID_ID)
    public UUID searchId;

    @NotNull
    @Schema(description = "finder featurer id", example = DTOExamples.FEATURER_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public Integer finderFeaturerId;

    @Schema(description = "finder params (featurer-specific hstore values)")
    public Map<String, String> finderParams;
}
