package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "SpaceRoleCountRqV1")
public class SpaceRoleCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public SpaceRoleSearchDTOv1 search;
}
