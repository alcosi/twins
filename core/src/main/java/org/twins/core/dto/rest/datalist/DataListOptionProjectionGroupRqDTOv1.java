package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionProjectionGroupField;
import org.twins.core.enums.sort.GroupSort;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionProjectionGroupRqV1")
public class DataListOptionProjectionGroupRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public DataListOptionProjectionSearchDTOv1 search;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<DataListOptionProjectionGroupField> groupFields;

    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
