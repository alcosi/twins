package org.twins.core.dto.rest.featurer;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FeaturerTypeCountRsV1")
public class FeaturerTypeCountRsDTOv1 extends Response {
    @Schema(description = "featurer types count matching the search")
    public Long count;
}
