package org.twins.core.dto.rest.trigger;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupRqDTOv1;
import org.twins.core.enums.sort.TwinTriggerTaskGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinTriggerTaskGroupRqV1")
public class TwinTriggerTaskGroupRqDTOv1 extends GroupRqDTOv1 {
    @Valid
    @Schema(description = "search params")
    public TwinTriggerTaskSearchDTOv1 search;

    @Size(max = 1)
    @Schema(description = "Group by fields")
    public Set<TwinTriggerTaskGroupField> groupFields;
}
