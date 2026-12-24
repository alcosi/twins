package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchPredicateExportSqlRqV1")
public class DataListOptionSearchPredicateExportSqlRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "data list option search predicate ids to export SQL for")
    public Set<UUID> dataListOptionSearchPredicateIds;
}
