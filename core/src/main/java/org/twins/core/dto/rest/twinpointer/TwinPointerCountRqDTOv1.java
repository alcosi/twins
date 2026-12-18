package org.twins.core.dto.rest.twinpointer;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinPointerCountRqV1")
public class TwinPointerCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinPointerSearchDTOv1 search;
}
