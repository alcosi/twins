package org.twins.core.dto.rest;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;

/**
 * Shared base for {@code <X>GroupConfiguredRqDTOv1} requests: carries the group-ordering pair
 * (VALUE/COUNT + direction). {@code narrow} and {@code groupFields} stay in subclasses —
 * they are typed per entity.
 */
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "GroupConfiguredRqV1")
public abstract class GroupConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
