package org.twins.core.dto.rest.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Map;

@Data
@Accessors(chain = true)
@Schema(name = "StorageCreateV1")
public class StorageCreateDTOv1 {
    @NotNull
    @Schema(description = "description", requiredMode = Schema.RequiredMode.REQUIRED)
    public String description;

    @NotNull
    @Schema(description = "storager featurer id", example = DTOExamples.FEATURER_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public Integer storagerFeaturerId;

    @Schema(description = "storager params (featurer-specific hstore values)")
    public Map<String, String> storagerParams;
}
