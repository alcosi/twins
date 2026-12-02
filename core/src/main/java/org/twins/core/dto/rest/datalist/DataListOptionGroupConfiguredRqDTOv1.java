package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.SearchConfiguredRqDTOv1;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.DataListOptionGroupField;
import org.twins.core.enums.sort.GroupSort;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "DataListOptionGroupConfiguredRqV1")
public class DataListOptionGroupConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    @Schema(description = "search narrowing")
    public DataListOptionSearchDTOv1 narrow;

    @Schema(description = "Group by fields")
    @Size(max = 2)
    public Set<DataListOptionGroupField> groupFields;

    @Schema(description = "Groups sorting")
    public GroupSort sort;

    @Schema(description = "Groups sort direction")
    public SortDirection sortDirection;
}
