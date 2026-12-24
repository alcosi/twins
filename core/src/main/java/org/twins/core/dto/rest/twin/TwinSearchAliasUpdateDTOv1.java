package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchAliasUpdateV1")
public class TwinSearchAliasUpdateDTOv1 {
    @NotNull
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "alias key, unique within a domain", example = DTOExamples.SEARCH_ALIAS)
    public String alias;

    @Schema(description = "twin search detector featurer id", example = DTOExamples.FEATURER_ID)
    public Integer twinSearchDetectorFeaturerId;

    @Schema(description = "twin search detector featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> twinSearchDetectorParams;
}
