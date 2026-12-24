package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchPredicateDuplicateV1")
public class TwinClassFieldSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original twin class field search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalTwinClassFieldSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another twin class field search config. Default: the twin class field search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newTwinClassFieldSearchConfigId;
}
