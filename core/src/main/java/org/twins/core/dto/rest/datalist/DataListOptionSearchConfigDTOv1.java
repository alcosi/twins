package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.HashMap;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.featurer.FeaturerDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigV1")
public class DataListOptionSearchConfigDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "domain id. null marks a system (global) row: readable from every domain, never editable", example = DTOExamples.DOMAIN_ID)
    public UUID domainId;

    @Schema(description = "search name", example = DTOExamples.NAME)
    public String name;

    @Schema(description = "force the configured sorting over client-requested sorts", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean forceSorting;

    @Schema(description = "sorter featurer id", example = DTOExamples.FEATURER_ID)
    @RelatedObject(type = FeaturerDTOv1.class, name = "sorterFeaturer")
    public Integer sorterFeaturerId;

    @Schema(description = "sorter featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> sorterParams;
}
