package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "SpaceRoleInvolveLinkedSearchV1")
public class SpaceRoleInvolveLinkedSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;
    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;
    @Schema(description = "source space role id list")
    public Set<UUID> propagationBySpaceRoleIdList;
    @Schema(description = "source space role id exclude list")
    public Set<UUID> propagationBySpaceRoleIdExcludeList;
    @Schema(description = "target space role id list")
    public Set<UUID> spaceRoleIdList;
    @Schema(description = "target space role id exclude list")
    public Set<UUID> spaceRoleIdExcludeList;
    @Schema(description = "link id list")
    public Set<UUID> linkIdList;
    @Schema(description = "link id exclude list")
    public Set<UUID> linkIdExcludeList;
    @Schema(description = "direction: true forward, false backward")
    public Boolean forwardElseBackward;
    @Schema(description = "name i18n like list")
    public Set<String> nameI18nLikeList;
    @Schema(description = "name i18n not like list")
    public Set<String> nameI18nNotLikeList;
    @Schema(description = "description i18n like list")
    public Set<String> descriptionI18nLikeList;
    @Schema(description = "description i18n not like list")
    public Set<String> descriptionI18nNotLikeList;
}
