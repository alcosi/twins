package org.twins.core.dto.rest.validator;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinValidatorCountRqV1")
public class TwinValidatorCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinValidatorSearchDTOv1 search;
}
