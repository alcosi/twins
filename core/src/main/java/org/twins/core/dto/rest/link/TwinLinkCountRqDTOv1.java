package org.twins.core.dto.rest.link;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinLinkCountRqV1")
public class TwinLinkCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinLinkSearchDTOv1 search;
}
