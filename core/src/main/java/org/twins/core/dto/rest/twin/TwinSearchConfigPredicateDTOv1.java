package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Map;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigPredicateV1")
public class TwinSearchConfigPredicateDTOv1 {
    @NotNull
    @Schema(description = "finder featurer id", example = DTOExamples.FEATURER_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public Integer finderFeaturerId;

    @Schema(description = "finder params (featurer-specific hstore values)")
    public Map<String, String> finderParams;

    @Schema(description = "predicate description (what this finder contributes to the search)")
    public String description;
}
