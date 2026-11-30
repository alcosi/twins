package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinCountRqV1")
public class TwinCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinSearchExtendedDTOv2 search;
}
