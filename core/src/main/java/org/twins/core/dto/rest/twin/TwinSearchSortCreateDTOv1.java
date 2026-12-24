package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.enums.SortDirection;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchSortCreateV1")
public class TwinSearchSortCreateDTOv1 {
    @NotNull
    @Schema(description = "twin search config id", example = DTOExamples.SEARCH_ID)
    public UUID searchId;

    @Schema(description = "position in ORDER BY, ascending", example = DTOExamples.COUNT)
    public Integer order;

    @NotNull
    @Schema(description = "twin class field to sort twins by", example = DTOExamples.TWIN_CLASS_FIELD_ID)
    public UUID twinClassFieldId;

    @Schema(description = "sort direction. Default: ASC")
    public SortDirection direction;
}
