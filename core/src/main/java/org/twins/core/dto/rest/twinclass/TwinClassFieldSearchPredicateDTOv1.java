package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.featurer.FeaturerDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

import java.util.HashMap;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchPredicateV1")
public class TwinClassFieldSearchPredicateDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "field finder featurer id")
    @RelatedObject(type = FeaturerDTOv1.class, name = "fieldFinderFeaturer")
    public Integer fieldFinderFeaturerId;

    @Schema(description = "field finder featurer params")
    public HashMap<String, String> fieldFinderParams;
}
