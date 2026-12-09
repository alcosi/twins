package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigPredicateSearchV1")
public class DataListOptionSearchConfigPredicateSearchDTOv1 {
    @Schema(description = "predicate id list")
    public Set<UUID> idList;

    @Schema(description = "predicate id exclude list")
    public Set<UUID> idExcludeList;

    @Schema(description = "parent configured search id list")
    public Set<UUID> searchIdList;

    @Schema(description = "parent configured search id exclude list")
    public Set<UUID> searchIdExcludeList;

    @Schema(description = "finder featurer id list", example = DTOExamples.FEATURER_ID)
    public Set<Integer> finderFeaturerIdList;

    @Schema(description = "finder featurer id exclude list")
    public Set<Integer> finderFeaturerIdExcludeList;
}
