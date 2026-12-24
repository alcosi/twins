package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchPredicateDuplicateV1")
public class DataListOptionSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original data list option search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalDataListOptionSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another data list option search config. Default: the data list option search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newDataListOptionSearchConfigId;
}
