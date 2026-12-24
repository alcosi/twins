package org.twins.core.dto.rest.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "UserSearchPredicateDuplicateV1")
public class UserSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original user search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalUserSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another user search config. Default: the user search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newUserSearchConfigId;
}
