package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchAliasCreateV1")
public class TwinSearchAliasCreateDTOv1 {
    @NotBlank
    @Schema(description = "alias key, unique within a domain", example = DTOExamples.SEARCH_ALIAS)
    public String alias;

    @NotNull
    @Schema(description = "twin search detector featurer id", example = DTOExamples.FEATURER_ID)
    public Integer twinSearchDetectorFeaturerId;

    @Schema(description = "twin search detector featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> twinSearchDetectorParams;
}
