package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigDuplicateV1")
public class TwinSearchConfigDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original twin search config id", example = DTOExamples.UUID_ID)
    public UUID originalTwinSearchConfigId;

    @Schema(description = "[optional] name of the copy. Default: the original name", example = DTOExamples.NAME)
    public String newName;

    @Schema(description = "copy predicates of the original too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean duplicatePredicates;

    @Schema(description = "copy sorts of the original too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean duplicateSorts;
}
