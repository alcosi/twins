package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Map;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigCreateV1")
public class TwinClassFieldSearchConfigCreateDTOv1 {
    @NotBlank
    @Schema(description = "search name", requiredMode = Schema.RequiredMode.REQUIRED)
    public String name;

    @Schema(description = "if true, the configured sorter always wins over client-requested sorts. Default: false")
    public Boolean forceSorting;

    @NotNull
    @Schema(description = "sorter featurer id", example = DTOExamples.FEATURER_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public Integer sorterFeaturerId;

    @Schema(description = "sorter params (featurer-specific hstore values)")
    public Map<String, String> sorterParams;
}
