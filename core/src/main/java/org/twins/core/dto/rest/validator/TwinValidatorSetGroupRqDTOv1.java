package org.twins.core.dto.rest.validator;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupRqDTOv1;
import org.twins.core.enums.sort.TwinValidatorSetGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinValidatorSetGroupRqV1")
public class TwinValidatorSetGroupRqDTOv1 extends GroupRqDTOv1 {
    @Valid
    @Schema(description = "search params")
    public TwinValidatorSetSearchDTOv1 search;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<TwinValidatorSetGroupField> groupFields;
}
