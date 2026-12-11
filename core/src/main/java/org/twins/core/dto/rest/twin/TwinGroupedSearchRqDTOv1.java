package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinGroupedSearchRqV1")
public class TwinGroupedSearchRqDTOv1 extends Request {
    @NotNull
    @Valid
    @Schema(description = "Twin filter (any mix of classes is allowed). Sort does not belong here")
    public TwinSearchDTOv1 search;

    @NotNull
    @Valid
    @Size(min = 1, max = 3)
    @Schema(description = "Grouping levels, top to bottom. Each level reads its key from the leaf")
    public List<@NotNull TwinGroupLevelDTOv1> levels;

    @Valid
    @Size(max = 2)
    @Schema(description = "Order of twins inside the last level. Any sortable field; a missing direction is ASC; duplicate fields are rejected. Empty means createdAt DESC, then id ASC")
    public List<@NotNull TwinSortDTOv1> memberSorts;
}
