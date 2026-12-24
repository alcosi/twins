package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.enums.SortDirection;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchSortV1")
public class TwinSearchSortDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "twin search config id", example = DTOExamples.SEARCH_ID)
    public UUID searchId;

    @Schema(description = "position in ORDER BY, ascending", example = DTOExamples.COUNT)
    public Integer order;

    @Schema(description = "twin class field to sort twins by", example = DTOExamples.TWIN_CLASS_FIELD_ID)
    public UUID twinClassFieldId;

    @Schema(description = "sort direction. Default: ASC")
    public SortDirection direction;
}
