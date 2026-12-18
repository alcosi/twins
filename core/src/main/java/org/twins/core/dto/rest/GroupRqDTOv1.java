package org.twins.core.dto.rest;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;

/**
 * Shared base for {@code <X>GroupRqDTOv1} requests: carries the group-ordering pair
 * (VALUE/COUNT + direction). {@code search} and {@code groupFields} stay in subclasses —
 * they are typed per entity.
 */
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "GroupRqV1")
public abstract class GroupRqDTOv1 extends Request {
    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
