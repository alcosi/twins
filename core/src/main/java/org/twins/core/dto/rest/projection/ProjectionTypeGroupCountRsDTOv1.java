package org.twins.core.dto.rest.projection;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "ProjectionTypeGroupCountRsV1")
public class ProjectionTypeGroupCountRsDTOv1 extends Response {
    @Schema(description = "projection type groups count matching the search")
    public Long count;
}
