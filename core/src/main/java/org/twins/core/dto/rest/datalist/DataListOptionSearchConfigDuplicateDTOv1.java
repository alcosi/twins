package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigDuplicateV1")
public class DataListOptionSearchConfigDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original configured search id", example = DTOExamples.SEARCH_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID originalSearchId;

    @Schema(description = "new search name. Null generates '<original name> (copy)'")
    public String newName;
}
