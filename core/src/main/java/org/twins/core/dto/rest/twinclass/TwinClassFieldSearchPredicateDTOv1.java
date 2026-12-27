package org.twins.core.dto.rest.twinclass;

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
@Schema(name = "TwinClassFieldSearchPredicateV1")
public class TwinClassFieldSearchPredicateDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "twin class field search config id", example = DTOExamples.SEARCH_ID)
    @RelatedObject(type = TwinClassFieldSearchConfigDTOv1.class, name = "search")
    public UUID searchId;

    @Schema(description = "finder featurer id", example = DTOExamples.FEATURER_ID)
    @RelatedObject(type = FeaturerDTOv1.class, name = "finderFeaturer")
    public Integer finderFeaturerId;

    @Schema(description = "finder featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> finderParams;

    @Deprecated
    @Schema(description = "[deprecated, use finderFeaturerId] field finder featurer id")
    @RelatedObject(type = FeaturerDTOv1.class, name = "fieldFinderFeaturer")
    public Integer fieldFinderFeaturerId;

    @Deprecated
    @Schema(description = "[deprecated, use finderParams] field finder featurer params")
    public HashMap<String, String> fieldFinderParams;
}
