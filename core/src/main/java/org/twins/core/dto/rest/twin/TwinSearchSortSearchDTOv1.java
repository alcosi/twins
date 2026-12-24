package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchSortSearchV1")
public class TwinSearchSortSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "twin search config id list")
    public Set<UUID> searchIdList;

    @Schema(description = "twin search config id exclude list")
    public Set<UUID> searchIdExcludeList;

    @Schema(description = "twin class field to sort twins by: id list")
    public Set<UUID> twinClassFieldIdList;

    @Schema(description = "twin class field to sort twins by: id exclude list")
    public Set<UUID> twinClassFieldIdExcludeList;
}
