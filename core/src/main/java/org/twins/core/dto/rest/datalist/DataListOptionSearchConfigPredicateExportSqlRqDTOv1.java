package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchConfigPredicateExportSqlRqV1")
public class DataListOptionSearchConfigPredicateExportSqlRqDTOv1 extends Request {
    @Schema(description = "predicate ids to export SQL for")
    public Set<UUID> predicateIds;
}
