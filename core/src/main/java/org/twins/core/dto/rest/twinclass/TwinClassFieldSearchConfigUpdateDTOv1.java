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
@Schema(name = "TwinClassFieldSearchConfigUpdateV1")
public class TwinClassFieldSearchConfigUpdateDTOv1 {
    @NotNull
    @Schema(description = "configured search id", example = DTOExamples.SEARCH_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID id;

    @Schema(description = "New name. Null keeps the current value")
    public String name;

    @Schema(description = "New force sorting flag. Null keeps the current value")
    public Boolean forceSorting;

    @Schema(description = "New sorter featurer id. Null keeps the current value", example = DTOExamples.FEATURER_ID)
    public Integer sorterFeaturerId;

    @Schema(description = "New sorter params (replaces the whole hstore map). Null keeps the current value")
    public Map<String, String> sorterParams;
}
