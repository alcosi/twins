package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinStatusTriggerCountRsV1")
public class TwinStatusTriggerCountRsDTOv1 extends Response {
    @Schema(description = "twin status triggers count matching the search")
    public Long count;
}
