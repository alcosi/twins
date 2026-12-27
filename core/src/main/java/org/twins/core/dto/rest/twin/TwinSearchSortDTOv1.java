package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.core.enums.SortDirection;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchSortV1")
public class TwinSearchSortDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "twin search config id", example = DTOExamples.SEARCH_ID)
    @RelatedObject(type = TwinSearchConfigDTOv1.class, name = "search")
    public UUID searchId;

    @Schema(description = "position in ORDER BY, ascending", example = DTOExamples.COUNT)
    public Integer order;

    @Schema(description = "twin class field to sort twins by", example = DTOExamples.TWIN_CLASS_FIELD_ID)
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;

    @Schema(description = "sort direction. Default: ASC")
    public SortDirection direction;
}
