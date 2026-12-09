package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigV1")
public class TwinClassFieldSearchConfigDTOv1 {
    @Schema(description = "configured search id", example = DTOExamples.SEARCH_ID)
    public UUID id;

    @Schema(description = "search name")
    public String name;

    @Schema(description = "if true, the configured sorter always wins over client-requested sorts")
    public Boolean forceSorting;

    @Schema(description = "sorter featurer id", example = DTOExamples.FEATURER_ID)
    public Integer sorterFeaturerId;

    @Schema(description = "sorter params (featurer-specific hstore values)")
    public Map<String, String> sorterParams;

    @Schema(description = "finder predicates — each is one finder featurer invocation accumulating criteria")
    public List<TwinClassFieldSearchConfigPredicateDTOv1> predicates;
}
