package org.twins.core.dto.rest.comment;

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
@Schema(name = "CommentSearchPredicateExportSqlRqV1")
public class CommentSearchPredicateExportSqlRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "comment search predicate ids to export SQL for")
    public Set<UUID> commentSearchPredicateIds;
}
