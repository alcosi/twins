package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.enums.sort.TwinClassFieldGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassFieldGroupRqV1")
public class TwinClassFieldGroupRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinClassFieldSearchDTOv1 search;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<TwinClassFieldGroupField> groupFields;

    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
