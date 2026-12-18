package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupConfiguredRqDTOv1;
import org.twins.core.enums.sort.TwinClassFieldGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinClassFieldGroupConfiguredRqV1")
public class TwinClassFieldGroupConfiguredRqDTOv1 extends GroupConfiguredRqDTOv1 {
    @Schema(description = "search narrowing")
    public TwinClassFieldSearchDTOv1 narrow;

    @Schema(description = "Group by fields")
    @Size(max = 2)
    public Set<TwinClassFieldGroupField> groupFields;
}
