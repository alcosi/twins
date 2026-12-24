package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassSearchConfigViewRsV1")
public class TwinClassSearchConfigViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin class search config")
    public TwinClassSearchConfigDTOv1 twinClassSearchConfig;
}
