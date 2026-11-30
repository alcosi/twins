package org.twins.core.dto.rest.featurer;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "FeaturerTypeCountRqV1")
public class FeaturerTypeCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public FeaturerTypeSearchDTOv1 search;
}
