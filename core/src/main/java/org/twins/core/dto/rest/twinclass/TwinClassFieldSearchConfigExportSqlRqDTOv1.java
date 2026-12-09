package org.twins.core.dto.rest.twinclass;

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
@Schema(name = "TwinClassFieldSearchConfigExportSqlRqV1")
public class TwinClassFieldSearchConfigExportSqlRqDTOv1 extends Request {
    @Schema(description = "configured search ids to export SQL for (predicates are always included)")
    public Set<UUID> searchIds;
}
