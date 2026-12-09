package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupDTOv1;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigGroupV1")
public class TwinClassFieldSearchConfigGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "force sorting flag of the group")
    public Boolean forceSorting;

    @Schema(description = "sorter featurer id of the group")
    public Integer sorterFeaturerId;
}
