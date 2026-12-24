package org.twins.core.dto.rest.user;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "UserSearchConfigListRsV1")
public class UserSearchConfigListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - user search config list")
    public List<UserSearchConfigDTOv1> userSearchConfigs;
}
