package org.twins.core.dto.rest.featurer;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupDTOv1;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "FeaturerGroupV1")
public class FeaturerGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "featurer type id")
    public Integer featurerTypeId;

    @Schema(description = "deprecated")
    public Boolean deprecated;
}
