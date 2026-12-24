package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigSearchV1")
public class TwinSearchConfigSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "name like list")
    public Set<String> nameLikeList;

    @Schema(description = "name not like list")
    public Set<String> nameNotLikeList;

    @Schema(description = "description like list")
    public Set<String> descriptionLikeList;

    @Schema(description = "description not like list")
    public Set<String> descriptionNotLikeList;

    @Schema(description = "permission required to run the search: id list")
    public Set<UUID> permissionIdList;

    @Schema(description = "permission required to run the search: id exclude list")
    public Set<UUID> permissionIdExcludeList;

    @Schema(description = "twin search alias id: id list")
    public Set<UUID> twinSearchAliasIdList;

    @Schema(description = "twin search alias id: id exclude list")
    public Set<UUID> twinSearchAliasIdExcludeList;

    @Schema(description = "forceSorting", example = DTOExamples.TERNARY)
    public Ternary forceSorting;

    @Schema(description = "head twin search id: id list")
    public Set<UUID> headTwinSearchIdList;

    @Schema(description = "head twin search id: id exclude list")
    public Set<UUID> headTwinSearchIdExcludeList;

    @Schema(description = "twin search executor featurer id list")
    public Set<Integer> twinSearchExecutorFeaturerIdList;

    @Schema(description = "twin search executor featurer id exclude list")
    public Set<Integer> twinSearchExecutorFeaturerIdExcludeList;
}
