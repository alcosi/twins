package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigSearchV1")
public class TwinClassFieldSearchConfigSearchDTOv1 {
    @Schema(description = "id list")
    public Set<UUID> idList;

    @Schema(description = "id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "name like list")
    public Set<String> nameLikeList;

    @Schema(description = "name not like list")
    public Set<String> nameNotLikeList;

    @Schema(description = "forceSorting", example = DTOExamples.TERNARY)
    public Ternary forceSorting;

    @Schema(description = "sorter featurer id list")
    public Set<Integer> sorterFeaturerIdList;

    @Schema(description = "sorter featurer id exclude list")
    public Set<Integer> sorterFeaturerIdExcludeList;
}
