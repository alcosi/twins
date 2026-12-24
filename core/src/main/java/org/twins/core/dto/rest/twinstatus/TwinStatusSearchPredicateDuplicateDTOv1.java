package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinStatusSearchPredicateDuplicateV1")
public class TwinStatusSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original twin status search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalTwinStatusSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another twin status search config. Default: the twin status search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newTwinStatusSearchConfigId;
}
