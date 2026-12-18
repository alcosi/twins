package org.twins.core.dto.rest.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "DomainBusinessAccountUserCountRsV1")
public class DomainBusinessAccountUserCountRsDTOv1 extends Response {
    @Schema(description = "domain business account users count matching the search")
    public Long count;
}
