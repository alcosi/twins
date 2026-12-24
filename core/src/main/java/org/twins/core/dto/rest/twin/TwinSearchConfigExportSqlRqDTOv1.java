package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchConfigExportSqlRqV1")
public class TwinSearchConfigExportSqlRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "twin search config ids to export SQL for")
    public Set<UUID> twinSearchConfigIds;

    @Schema(description = "export predicates too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean includePredicates;

    @Schema(description = "export sorts too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean includeSorts;

    @Schema(description = "export the referenced twin search aliases too (written first, FK-safe). Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean includeAliases;
}
