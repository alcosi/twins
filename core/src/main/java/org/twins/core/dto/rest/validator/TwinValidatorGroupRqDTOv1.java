package org.twins.core.dto.rest.validator;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupRqDTOv1;
import org.twins.core.enums.sort.TwinValidatorGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinValidatorGroupRqV1")
public class TwinValidatorGroupRqDTOv1 extends GroupRqDTOv1 {
    @Valid
    @Schema(description = "search params")
    public TwinValidatorSearchDTOv1 search;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<TwinValidatorGroupField> groupFields;
}
