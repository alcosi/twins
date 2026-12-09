package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.GroupDTOv1;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigPredicateGroupV1")
public class DataListOptionSearchConfigPredicateGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "parent configured search id of the group", example = DTOExamples.UUID_ID)
    public UUID searchId;

    @Schema(description = "finder featurer id of the group", example = DTOExamples.FEATURER_ID)
    public Integer finderFeaturerId;
}
