package org.twins.core.dto.rest.factory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FactoryBranchCountRsV1")
public class FactoryBranchCountRsDTOv1 extends Response {
    @Schema(description = "factory branches count matching the search")
    public Long count;
}
