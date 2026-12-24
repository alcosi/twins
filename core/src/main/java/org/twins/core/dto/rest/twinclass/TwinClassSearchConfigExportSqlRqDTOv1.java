package org.twins.core.dto.rest.twinclass;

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
@Schema(name = "TwinClassSearchConfigExportSqlRqV1")
public class TwinClassSearchConfigExportSqlRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "twin class search config ids to export SQL for")
    public Set<UUID> twinClassSearchConfigIds;

    @Schema(description = "export predicates too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean includePredicates;
}
