package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinGroupRqV1")
public class TwinGroupRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public TwinSearchExtendedDTOv2 search;

    @Size(max = 2)
    @Schema(description = "Group by TwinClassFieldId UUIDs. Supported: Basic fields and dynamic fields")
    public Set<UUID> groupFields;

    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
