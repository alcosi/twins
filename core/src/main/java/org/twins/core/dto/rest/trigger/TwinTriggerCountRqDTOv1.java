package org.twins.core.dto.rest.trigger;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinTriggerCountRqV1")
public class TwinTriggerCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinTriggerSearchDTOv1 search;
}
