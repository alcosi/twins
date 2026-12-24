package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchAliasDuplicateV1")
public class TwinSearchAliasDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original twin search alias id", example = DTOExamples.UUID_ID)
    public UUID originalTwinSearchAliasId;

    @NotBlank
    @Schema(description = "alias key of the copy, unique within a domain", example = DTOExamples.SEARCH_ALIAS)
    public String newAlias;
}
