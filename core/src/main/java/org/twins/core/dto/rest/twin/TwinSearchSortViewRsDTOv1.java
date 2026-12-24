package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchSortViewRsV1")
public class TwinSearchSortViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin search sort")
    public TwinSearchSortDTOv1 twinSearchSort;
}
