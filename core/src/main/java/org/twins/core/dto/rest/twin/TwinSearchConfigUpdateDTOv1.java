package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigUpdateV1")
public class TwinSearchConfigUpdateDTOv1 {
    @NotNull
    @Schema(description = "configured search id", example = DTOExamples.SEARCH_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID id;

    @Schema(description = "New name. Null keeps the current value")
    public String name;

    @Schema(description = "New description. Null keeps the current value")
    public String description;

    @Schema(description = "New permission id. Null keeps the current value", example = DTOExamples.PERMISSION_ID)
    public UUID permissionId;

    @Schema(description = "New alias id. Null keeps the current value")
    public UUID twinSearchAliasId;

    @Schema(description = "New force sorting flag. Null keeps the current value")
    public Boolean forceSorting;

    @Schema(description = "New head search id. Null keeps the current value", example = DTOExamples.SEARCH_ID)
    public UUID headTwinSearchId;

    @Schema(description = "New search executor featurer id. Null keeps the current value", example = DTOExamples.FEATURER_ID)
    public Integer executorFeaturerId;

    @Schema(description = "New executor params (replaces the whole hstore map). Null keeps the current value")
    public Map<String, String> executorParams;

    @Valid
    @Schema(description = "New predicates (replaces the whole predicate list). Null keeps the current predicates")
    public List<TwinSearchConfigPredicateDTOv1> predicates;

    @Valid
    @Schema(description = "New sorts (replaces the whole sort list). Null keeps the current sorts")
    public List<TwinSearchConfigSortDTOv1> sorts;
}
