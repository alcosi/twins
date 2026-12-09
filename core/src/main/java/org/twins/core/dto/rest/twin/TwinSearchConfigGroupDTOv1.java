package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupDTOv1;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigGroupV1")
public class TwinSearchConfigGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "force sorting flag of the group")
    public Boolean forceSorting;

    @Schema(description = "permission id of the group")
    public UUID permissionId;

    @Schema(description = "twin search alias id of the group")
    public UUID twinSearchAliasId;

    @Schema(description = "head twin search id of the group")
    public UUID headTwinSearchId;

    @Schema(description = "executor featurer id of the group")
    public Integer executorFeaturerId;
}
