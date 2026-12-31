package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "SpaceRoleInvolveHeadViewRsV1")
public class SpaceRoleInvolveHeadViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "space role involve head rule")
    public SpaceRoleInvolveHeadDTOv1 spaceRoleInvolveHead;
}
