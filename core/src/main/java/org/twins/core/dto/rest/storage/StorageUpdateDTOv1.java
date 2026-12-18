package org.twins.core.dto.rest.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "StorageUpdateV1")
public class StorageUpdateDTOv1 {
    @NotNull
    @Schema(description = "storage id", example = DTOExamples.RESOURCE_STORAGE_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID id;

    @Schema(description = "New description. Null keeps the current value")
    public String description;

    @Schema(description = "New storager params (replaces the whole hstore map). Null keeps the current value")
    public Map<String, String> storagerParams;
}
