package org.twins.core.dto.rest.trigger;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinTriggerCountRsV1")
public class TwinTriggerCountRsDTOv1 extends Response {
    @Schema(description = "twin triggers count matching the search")
    public Long count;
}
