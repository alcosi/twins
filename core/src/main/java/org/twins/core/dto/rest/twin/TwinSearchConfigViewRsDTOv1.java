package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchConfigViewRsV1")
public class TwinSearchConfigViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin search config")
    public TwinSearchConfigDTOv1 twinSearchConfig;
}
