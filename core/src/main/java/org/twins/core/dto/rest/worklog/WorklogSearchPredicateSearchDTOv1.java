package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(name = "WorklogSearchPredicateSearchV1")
public class WorklogSearchPredicateSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "worklog search config id list")
    public Set<UUID> searchIdList;

    @Schema(description = "worklog search config id exclude list")
    public Set<UUID> searchIdExcludeList;

    @Schema(description = "finder featurer id list")
    public Set<Integer> finderFeaturerIdList;

    @Schema(description = "finder featurer id exclude list")
    public Set<Integer> finderFeaturerIdExcludeList;
}
