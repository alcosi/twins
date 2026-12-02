package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinClassFieldValidatorCountRsV1")
public class TwinClassFieldValidatorCountRsDTOv1 extends Response {
    @Schema(description = "twin class field validators count matching the search")
    public Long count;
}
