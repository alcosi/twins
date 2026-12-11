package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinGroupLevelV1")
public class TwinGroupLevelDTOv1 {
    @NotNull
    @Schema(description = "Twin class field id. A column, a countable dynamic field, or a link-typed field")
    public UUID fieldId;

    @Schema(description = "What to order by at this level: VALUE — the displayed group key, COUNT — the subtree size. Default VALUE")
    public GroupSort sort;

    @Schema(description = "Order direction of nodes at this level. Default ASC")
    public SortDirection sortDirection;
}
