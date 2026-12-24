package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinClassFieldSearchPredicateCountRsV1")
public class TwinClassFieldSearchPredicateCountRsDTOv1 extends Response {
    @Schema(description = "twin class field search predicates count matching the search")
    public Long count;
}
