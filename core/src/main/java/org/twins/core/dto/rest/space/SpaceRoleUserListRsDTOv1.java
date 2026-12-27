package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "SpaceRoleUserListRsV1")
public class SpaceRoleUserListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "space role users")
    public List<SpaceRoleUserDTOv1> spaceRoleUsers;
}
