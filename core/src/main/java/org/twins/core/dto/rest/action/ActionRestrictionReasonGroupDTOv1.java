package org.twins.core.dto.rest.action;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupDTOv1;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "ActionRestrictionReasonGroupV1")
public class ActionRestrictionReasonGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "action restriction reason type")
    public String type;
}
