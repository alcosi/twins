package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.SearchConfiguredRqDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinGroupConfiguredRqV1")
public class TwinGroupConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    @Schema(description = "search narrowing")
    public TwinSearchExtendedDTOv2 narrow;

    @Size(max = 2)
    @Schema(description = "Group by TwinClassFieldId UUIDs. Supported: Basic fields and dynamic fields")
    public Set<UUID> groupFields;

    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
