package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigCreateV1")
public class TwinSearchConfigCreateDTOv1 {
    @NotBlank
    @Schema(description = "search name", requiredMode = Schema.RequiredMode.REQUIRED)
    public String name;

    @Schema(description = "search description")
    public String description;

    @Schema(description = "permission restricting this search. Null — available to everyone in the domain", example = DTOExamples.PERMISSION_ID)
    public UUID permissionId;

    @Schema(description = "alias this search is bound to")
    public UUID twinSearchAliasId;

    @Schema(description = "if true, the configured sorts always win over client-requested sorts. Default: false")
    public Boolean forceSorting;

    @Schema(description = "head search id", example = DTOExamples.SEARCH_ID)
    public UUID headTwinSearchId;

    @Schema(description = "search executor featurer id. Null uses the default by-predicates executor", example = DTOExamples.FEATURER_ID)
    public Integer executorFeaturerId;

    @Schema(description = "executor params (featurer-specific hstore values)")
    public Map<String, String> executorParams;

    @Valid
    @Schema(description = "finder predicates — each is one finder featurer invocation accumulating criteria")
    public List<TwinSearchConfigPredicateDTOv1> predicates;

    @Valid
    @Schema(description = "configured sorts, in order (list index becomes the sort order)")
    public List<TwinSearchConfigSortDTOv1> sorts;
}
