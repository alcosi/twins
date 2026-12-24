package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchPredicateCreateV1")
public class TwinSearchPredicateCreateDTOv1 {
    @NotNull
    @Schema(description = "twin search config id", example = DTOExamples.SEARCH_ID)
    public UUID searchId;

    @Schema(description = "description", example = DTOExamples.DESCRIPTION)
    public String description;

    @NotNull
    @Schema(description = "finder featurer id", example = DTOExamples.FEATURER_ID)
    public Integer finderFeaturerId;

    @Schema(description = "finder featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> finderParams;
}
