package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchPredicateSearchV1")
public class DataListOptionSearchPredicateSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "data list option search config id list")
    public Set<UUID> searchIdList;

    @Schema(description = "data list option search config id exclude list")
    public Set<UUID> searchIdExcludeList;

    @Schema(description = "finder featurer id list")
    public Set<Integer> finderFeaturerIdList;

    @Schema(description = "finder featurer id exclude list")
    public Set<Integer> finderFeaturerIdExcludeList;
}
