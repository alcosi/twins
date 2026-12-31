package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "SpaceRoleInvolveLinkedViewRsV1")
public class SpaceRoleInvolveLinkedViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "space role involve linked rule")
    public SpaceRoleInvolveLinkedDTOv1 spaceRoleInvolveLinked;
}
