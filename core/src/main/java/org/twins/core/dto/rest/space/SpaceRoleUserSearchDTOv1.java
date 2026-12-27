package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "SpaceRoleUserSearchV1")
public class SpaceRoleUserSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;
    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;
    @Schema(description = "space twin id list")
    public Set<UUID> twinIdList;
    @Schema(description = "space twin id exclude list")
    public Set<UUID> twinIdExcludeList;
    @Schema(description = "space role id list")
    public Set<UUID> spaceRoleIdList;
    @Schema(description = "space role id exclude list")
    public Set<UUID> spaceRoleIdExcludeList;
    @Schema(description = "user id list")
    public Set<UUID> userIdList;
    @Schema(description = "user id exclude list")
    public Set<UUID> userIdExcludeList;
    @Schema(description = "user name like list")
    public Set<String> userNameLikeList;
    @Schema(description = "user name not like list")
    public Set<String> userNameNotLikeList;
}
