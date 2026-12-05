package org.twins.core.dto.rest.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DataTimeRangeDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "StorageSearchV1")
public class StorageSearchDTOv1 {
    @Size(max = 50)
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Size(max = 50)
    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Size(max = 50)
    @Schema(description = "description like list")
    public Set<String> descriptionLikeList;

    @Size(max = 50)
    @Schema(description = "description not like list")
    public Set<String> descriptionNotLikeList;

    @Size(max = 50)
    @Schema(description = "storager featurer id list")
    public Set<Integer> storagerFeaturerIdList;

    @Size(max = 50)
    @Schema(description = "storager featurer id exclude list")
    public Set<Integer> storagerFeaturerIdExcludeList;

    @Schema(description = "created at")
    public DataTimeRangeDTOv1 createdAt;

    @Schema(description = "updated at")
    public DataTimeRangeDTOv1 updatedAt;
}
