package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassFieldSearchConfigViewRsV1")
public class TwinClassFieldSearchConfigViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin class field search config")
    public TwinClassFieldSearchConfigDTOv1 twinClassFieldSearchConfig;
}
