package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.featurer.FeaturerDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

import java.util.HashMap;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinStatusSearchPredicateV1")
public class TwinStatusSearchPredicateDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "twin status search config id", example = DTOExamples.SEARCH_ID)
    @RelatedObject(type = TwinStatusSearchConfigDTOv1.class, name = "search")
    public UUID searchId;

    @Schema(description = "finder featurer id", example = DTOExamples.FEATURER_ID)
    @RelatedObject(type = FeaturerDTOv1.class, name = "finderFeaturer")
    public Integer finderFeaturerId;

    @Schema(description = "finder featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> finderParams;
}
