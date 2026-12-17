package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.enums.twin.TwinAliasType;

@Data
@Accessors(fluent = true)
@Schema(name = "TwinAliasV1")
public class TwinAliasDTOv1 {
    @Schema(description = "Alias type: D domain, C twin class, B business account + twin class, S/K/T alias space, "
            + "M main alias produced by a custom alias generator")
    public TwinAliasType type;

    @Schema(description = "Alias value", example = "TOOL-B224")
    public String key;

    @Schema(description = "Archived: replaced by a newer alias of the same type, still resolves to the twin")
    public boolean archived;
}
