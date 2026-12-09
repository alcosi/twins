package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigSearchV1")
public class TwinClassFieldSearchConfigSearchDTOv1 {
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

    @Schema(description = "force sorting ternary filter")
    public Ternary forceSorting;

    @Size(max = 50)
    @Schema(description = "sorter featurer id list", example = DTOExamples.FEATURER_ID)
    public Set<Integer> sorterFeaturerIdList;

    @Size(max = 50)
    @Schema(description = "sorter featurer id exclude list")
    public Set<Integer> sorterFeaturerIdExcludeList;
}
