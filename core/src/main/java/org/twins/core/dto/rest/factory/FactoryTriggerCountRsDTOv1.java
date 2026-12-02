package org.twins.core.dto.rest.factory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinFactoryTriggerCountRsV1")
public class FactoryTriggerCountRsDTOv1 extends Response {
    @Schema(description = "factory triggers count matching the search")
    public Long count;
}
