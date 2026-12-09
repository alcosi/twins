package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigV1")
public class TwinSearchConfigDTOv1 {
    @Schema(description = "configured search id", example = DTOExamples.SEARCH_ID)
    public UUID id;

    @Schema(description = "search name")
    public String name;

    @Schema(description = "search description")
    public String description;

    @Schema(description = "permission restricting this search. Null — available to everyone in the domain", example = DTOExamples.PERMISSION_ID)
    public UUID permissionId;

    @Schema(description = "alias this search is bound to (the alias keeps the api stable when the search is replaced)")
    public UUID twinSearchAliasId;

    @Schema(description = "if true, the configured sorts always win over client-requested sorts")
    public Boolean forceSorting;

    @Schema(description = "head search id — when set, the search runs against the head twins of the referenced search's results")
    public UUID headTwinSearchId;

    @Schema(description = "search executor featurer id", example = DTOExamples.FEATURER_ID)
    public Integer executorFeaturerId;

    @Schema(description = "executor params (featurer-specific hstore values)")
    public Map<String, String> executorParams;

    @Schema(description = "creation timestamp")
    public LocalDateTime createdAt;

    @Schema(description = "finder predicates — each is one finder featurer invocation accumulating criteria")
    public List<TwinSearchConfigPredicateDTOv1> predicates;

    @Schema(description = "configured sorts (twin_search_sort rows, in order)")
    public List<TwinSearchConfigSortDTOv1> sorts;
}
