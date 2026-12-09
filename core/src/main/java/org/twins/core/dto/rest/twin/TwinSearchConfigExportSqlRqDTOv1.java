package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.Set;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigExportSqlRqV1")
public class TwinSearchConfigExportSqlRqDTOv1 extends Request {
    @Schema(description = "configured search ids to export SQL for (predicates and sorts are always included)")
    public Set<UUID> searchIds;
}
