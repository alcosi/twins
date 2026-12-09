package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.enums.SortDirection;

import java.util.UUID;

/**
 * One twin_search_sort row: sort twins by the given twin class field in the given direction.
 * The position inside the request list becomes the sort order.
 */
@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigSortV1")
public class TwinSearchConfigSortDTOv1 {
    @NotNull
    @Schema(description = "twin class field id to sort by", example = DTOExamples.TWIN_CLASS_FIELD_ID, requiredMode = Schema.RequiredMode.REQUIRED)
    public UUID twinClassFieldId;

    @NotNull
    @Schema(description = "sort direction: ASC or DESC", requiredMode = Schema.RequiredMode.REQUIRED)
    public SortDirection direction;
}
