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
@Schema(name = "TwinClassFieldSearchConfigUpdateV1")
public class TwinClassFieldSearchConfigUpdateDTOv1 {
    @NotNull
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "search name", example = DTOExamples.NAME)
    public String name;

    @Schema(description = "force the configured sorting over client-requested sorts", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean forceSorting;

    @Schema(description = "sorter featurer id", example = DTOExamples.FEATURER_ID)
    public Integer sorterFeaturerId;

    @Schema(description = "sorter featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> sorterParams;
}
