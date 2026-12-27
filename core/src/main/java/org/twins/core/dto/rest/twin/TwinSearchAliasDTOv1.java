package org.twins.core.dto.rest.twin;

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
@Schema(name = "TwinSearchAliasV1")
public class TwinSearchAliasDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "true for a system (global) row: readable from every domain, never editable", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean global;

    @Schema(description = "alias key, unique within a domain", example = DTOExamples.SEARCH_ALIAS)
    public String alias;

    @Schema(description = "twin search detector featurer id", example = DTOExamples.FEATURER_ID)
    @RelatedObject(type = FeaturerDTOv1.class, name = "twinSearchDetectorFeaturer")
    public Integer twinSearchDetectorFeaturerId;

    @Schema(description = "twin search detector featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> twinSearchDetectorParams;
}
