package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.featurer.FeaturerDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigV1")
public class TwinSearchConfigDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "domain id. null marks a system (global) row: readable from every domain, never editable", example = DTOExamples.DOMAIN_ID)
    public UUID domainId;

    @Schema(description = "search name", example = DTOExamples.NAME)
    public String name;

    @Schema(description = "description", example = DTOExamples.DESCRIPTION)
    public String description;

    @Schema(description = "permission required to run the search", example = DTOExamples.PERMISSION_ID)
    public UUID permissionId;

    @Schema(description = "twin search alias id", example = DTOExamples.UUID_ID)
    public UUID twinSearchAliasId;

    @Schema(description = "force the configured sorting (twin_search_sort rows) over client-requested sorts", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean forceSorting;

    @Schema(description = "head twin search id", example = DTOExamples.SEARCH_ID)
    public UUID headTwinSearchId;

    @Schema(description = "created at", example = DTOExamples.INSTANT)
    public Timestamp createdAt;

    @Schema(description = "twin search executor featurer id", example = DTOExamples.FEATURER_ID)
    @RelatedObject(type = FeaturerDTOv1.class, name = "twinSearchExecutorFeaturer")
    public Integer twinSearchExecutorFeaturerId;

    @Schema(description = "twin search executor featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> twinSearchExecutorParams;
}
