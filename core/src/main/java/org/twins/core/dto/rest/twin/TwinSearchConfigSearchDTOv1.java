package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.DataTimeRangeDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigSearchV1")
public class TwinSearchConfigSearchDTOv1 {
    @Size(max = 50)
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Size(max = 50)
    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Size(max = 50)
    @Schema(description = "name like list")
    public Set<String> nameLikeList;

    @Size(max = 50)
    @Schema(description = "name not like list")
    public Set<String> nameNotLikeList;

    @Size(max = 50)
    @Schema(description = "description like list")
    public Set<String> descriptionLikeList;

    @Size(max = 50)
    @Schema(description = "description not like list")
    public Set<String> descriptionNotLikeList;

    @Schema(description = "force sorting ternary filter")
    public Ternary forceSorting;

    @Size(max = 50)
    @Schema(description = "permission id list")
    public Set<UUID> permissionIdList;

    @Size(max = 50)
    @Schema(description = "permission id exclude list")
    public Set<UUID> permissionIdExcludeList;

    @Size(max = 50)
    @Schema(description = "twin search alias id list")
    public Set<UUID> twinSearchAliasIdList;

    @Size(max = 50)
    @Schema(description = "twin search alias id exclude list")
    public Set<UUID> twinSearchAliasIdExcludeList;

    @Size(max = 50)
    @Schema(description = "head twin search id list")
    public Set<UUID> headTwinSearchIdList;

    @Size(max = 50)
    @Schema(description = "head twin search id exclude list")
    public Set<UUID> headTwinSearchIdExcludeList;

    @Size(max = 50)
    @Schema(description = "executor featurer id list", example = DTOExamples.FEATURER_ID)
    public Set<Integer> executorFeaturerIdList;

    @Size(max = 50)
    @Schema(description = "executor featurer id exclude list")
    public Set<Integer> executorFeaturerIdExcludeList;

    @Schema(description = "created at range")
    public DataTimeRangeDTOv1 createdAt;
}
