package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigCreateV1")
public class TwinClassFieldSearchConfigCreateDTOv1 {
    @NotBlank
    @Schema(description = "search name", example = DTOExamples.NAME)
    public String name;

    @Schema(description = "force the configured sorting over client-requested sorts", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean forceSorting;

    @NotNull
    @Schema(description = "sorter featurer id", example = DTOExamples.FEATURER_ID)
    public Integer sorterFeaturerId;

    @Schema(description = "sorter featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> sorterParams;
}
