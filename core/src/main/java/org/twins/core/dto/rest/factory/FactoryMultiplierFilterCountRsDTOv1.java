package org.twins.core.dto.rest.factory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FactoryMultiplierFilterCountRsV1")
public class FactoryMultiplierFilterCountRsDTOv1 extends Response {
    @Schema(description = "factory multiplier filters count matching the search")
    public Long count;
}
