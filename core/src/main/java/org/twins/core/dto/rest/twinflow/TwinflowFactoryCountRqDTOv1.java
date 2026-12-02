package org.twins.core.dto.rest.twinflow;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinflowFactoryCountRqV1")
public class TwinflowFactoryCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinflowFactorySearchDTOv1 search;
}
