package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.featurer.FeaturerDTOv1;
import org.twins.core.dto.rest.permission.PermissionDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigV1")
public class TwinSearchConfigDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "true for a system (global) row: readable from every domain, never editable", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean global;

    @Schema(description = "search name", example = DTOExamples.NAME)
    public String name;

    @Schema(description = "description", example = DTOExamples.DESCRIPTION)
    public String description;

    @Schema(description = "permission required to run the search", example = DTOExamples.PERMISSION_ID)
    @RelatedObject(type = PermissionDTOv1.class, name = "permission")
    public UUID permissionId;

    @Schema(description = "twin search alias id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = TwinSearchAliasDTOv1.class, name = "twinSearchAlias")
    public UUID twinSearchAliasId;

    @Schema(description = "force the configured sorting (twin_search_sort rows) over client-requested sorts", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean forceSorting;

    @Schema(description = "head twin search id", example = DTOExamples.SEARCH_ID)
    @RelatedObject(type = TwinSearchConfigDTOv1.class, name = "headTwinSearch")
    public UUID headTwinSearchId;

    @Schema(description = "created at", example = DTOExamples.INSTANT)
    public Timestamp createdAt;

    @Schema(description = "twin search executor featurer id", example = DTOExamples.FEATURER_ID)
    @RelatedObject(type = FeaturerDTOv1.class, name = "twinSearchExecutorFeaturer")
    public Integer twinSearchExecutorFeaturerId;

    @Schema(description = "twin search executor featurer params", example = DTOExamples.FEATURER_PARAM)
    public HashMap<String, String> twinSearchExecutorParams;
}
