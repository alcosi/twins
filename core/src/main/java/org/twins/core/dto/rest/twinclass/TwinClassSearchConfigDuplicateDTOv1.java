package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassSearchConfigDuplicateV1")
public class TwinClassSearchConfigDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original twin class search config id", example = DTOExamples.UUID_ID)
    public UUID originalTwinClassSearchConfigId;

    @Schema(description = "[optional] name of the copy. Default: the original name", example = DTOExamples.NAME)
    public String newName;

    @Schema(description = "copy predicates of the original too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean duplicatePredicates;
}
