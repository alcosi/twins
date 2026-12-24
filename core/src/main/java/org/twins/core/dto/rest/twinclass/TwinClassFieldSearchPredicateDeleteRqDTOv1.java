package org.twins.core.dto.rest.twinclass;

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
@Schema(name = "TwinClassFieldSearchPredicateDeleteRqV1")
public class TwinClassFieldSearchPredicateDeleteRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "twin class field search predicate id list to delete")
    public Set<UUID> twinClassFieldSearchPredicateIdList;
}
