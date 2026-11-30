package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassFieldCountRqV1")
public class TwinClassFieldCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinClassFieldSearchDTOv1 search;
}
