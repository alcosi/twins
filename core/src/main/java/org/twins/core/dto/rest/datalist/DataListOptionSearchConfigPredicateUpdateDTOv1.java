package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigPredicateUpdateV1")
public class DataListOptionSearchConfigPredicateUpdateDTOv1 {
    @NotNull
    @Schema(description = "predicate id", example = DTOExamples.UUID_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID id;

    @Schema(description = "finder featurer id (null/0 with params = params-only update on the current featurer)", example = DTOExamples.FEATURER_ID)
    public Integer finderFeaturerId;

    @Schema(description = "finder params (featurer-specific hstore values)")
    public Map<String, String> finderParams;
}
