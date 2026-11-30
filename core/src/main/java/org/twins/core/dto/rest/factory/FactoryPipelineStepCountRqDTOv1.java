package org.twins.core.dto.rest.factory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "FactoryPipelineStepCountRqV1")
public class FactoryPipelineStepCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public FactoryPipelineStepSearchDTOv1 search;
}
