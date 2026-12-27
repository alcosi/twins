package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.SearchConfiguredRqDTOv1;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "SpaceRoleUserSearchConfiguredRqV1")
public class SpaceRoleUserSearchConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    @Schema(description = "search narrow")
    public SpaceRoleUserSearchDTOv1 narrow;

    @Valid
    @Size(max = 2)
    @Schema(description = "Sort rules. Max 2 fields; list order defines precedence. Default: createdAt DESC")
    public List<SpaceRoleUserSortDTOv1> sorts;
}
