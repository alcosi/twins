package org.twins.core.dto.rest.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DomainBusinessAccountUserGroupField;
import org.twins.core.enums.sort.GroupSort;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DomainBusinessAccountUserGroupRqV1")
public class DomainBusinessAccountUserGroupRqDTOv1 extends Request {
    @Schema(description = "search params")
    public DomainBusinessAccountUserSearchDTOv1 search;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<DomainBusinessAccountUserGroupField> groupFields;

    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
