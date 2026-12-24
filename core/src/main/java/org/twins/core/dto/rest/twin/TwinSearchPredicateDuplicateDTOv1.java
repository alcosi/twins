package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchPredicateDuplicateV1")
public class TwinSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original twin search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalTwinSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another twin search config. Default: the twin search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newTwinSearchConfigId;
}
