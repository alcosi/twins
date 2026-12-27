package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.GroupDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twin.TwinDTOv2;
import org.twins.core.dto.rest.user.UserDTOv1;

import java.util.UUID;

/**
 * A grouped count row over the space role user search. Not to be confused with
 * {@code SpaceRoleUserGroupDTOv1} — the DTO of the {@code space_role_user_group} entity.
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "SpaceRoleUsersGroupV1")
public class SpaceRoleUsersGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "space twin id", example = DTOExamples.TWIN_ID)
    @RelatedObject(type = TwinDTOv2.class, name = "twin")
    public UUID twinId;

    @Schema(description = "space role id", example = DTOExamples.SPACE_ROLE)
    @RelatedObject(type = SpaceRoleDTOv1.class, name = "spaceRole")
    public UUID spaceRoleId;

    @Schema(description = "user id", example = DTOExamples.USER_ID)
    @RelatedObject(type = UserDTOv1.class, name = "user")
    public UUID userId;
}
