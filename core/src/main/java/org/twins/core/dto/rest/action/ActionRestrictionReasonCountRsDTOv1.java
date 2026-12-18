package org.twins.core.dto.rest.action;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "ActionRestrictionReasonCountRsV1")
public class ActionRestrictionReasonCountRsDTOv1 extends Response {
    @Schema(description = "action restriction reasons count matching the search")
    public Long count;
}
