package org.twins.core.dto.rest.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "DomainBusinessAccountCountRsV1")
public class DomainBusinessAccountCountRsDTOv1 extends Response {
    @Schema(description = "domain business accounts count matching the search")
    public Long count;
}
