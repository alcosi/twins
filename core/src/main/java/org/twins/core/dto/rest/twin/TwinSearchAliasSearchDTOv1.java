package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchAliasSearchV1")
public class TwinSearchAliasSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "alias like list")
    public Set<String> aliasLikeList;

    @Schema(description = "alias not like list")
    public Set<String> aliasNotLikeList;

    @Schema(description = "twin search detector featurer id list")
    public Set<Integer> twinSearchDetectorFeaturerIdList;

    @Schema(description = "twin search detector featurer id exclude list")
    public Set<Integer> twinSearchDetectorFeaturerIdExcludeList;
}
