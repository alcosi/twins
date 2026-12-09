package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigCountRqV1")
public class TwinSearchConfigCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinSearchConfigSearchDTOv1 search;
}
