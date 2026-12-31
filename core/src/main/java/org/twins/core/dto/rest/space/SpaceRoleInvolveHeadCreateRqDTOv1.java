package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@Schema(name = "SpaceRoleInvolveHeadCreateRqV1")
public class SpaceRoleInvolveHeadCreateRqDTOv1 extends Request {
    @Valid
    @Schema(description = "space role involve head rules")
    public List<SpaceRoleInvolveHeadCreateDTOv1> spaceRoleInvolveHeadList;
}
