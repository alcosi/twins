package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchPredicateCreateV1")
public class TwinClassFieldSearchPredicateCreateDTOv1 {
    @NotNull
    @Schema(description = "twin class field search config id", example = DTOExamples.SEARCH_ID)
    public UUID searchId;

    @NotNull
    @Schema(description = "finder featurer id", example = DTOExamples.FEATURER_ID)
    public Integer finderFeaturerId;

    @Schema(description = "finder featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> finderParams;
}
