package org.twins.core.dto.rest.space;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOConfig;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.user.UserDTOv1;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "SpaceRoleInvolveHeadV1")
public class SpaceRoleInvolveHeadDTOv1 {
    @Schema(description = "id", example = DTOExamples.SPACE_ROLE_INVOLVE_HEAD_ID)
    public UUID id;

    @Schema(description = "source space role id whose members are involved", example = DTOExamples.SPACE_ROLE_ID)
    @RelatedObject(type = SpaceRoleDTOv1.class, name = "propagationBySpaceRole")
    public UUID propagationBySpaceRoleId;

    @Schema(description = "target space role id", example = DTOExamples.SPACE_ROLE_ID)
    @RelatedObject(type = SpaceRoleDTOv1.class, name = "spaceRole")
    public UUID spaceRoleId;

    @Schema(description = "name", example = DTOExamples.NAME)
    public String name;

    @Schema(description = "description", example = DTOExamples.DESCRIPTION)
    public String description;

    @Schema(description = "created by user id", example = DTOExamples.USER_ID)
    @RelatedObject(type = UserDTOv1.class, name = "createdByUser")
    public UUID createdByUserId;

    @JsonFormat(pattern = DTOConfig.DATE_FORMAT)
    @Schema(description = "created at", example = DTOExamples.INSTANT)
    public LocalDateTime createdAt;
}
