package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassFieldSearchPredicateListRsV1")
public class TwinClassFieldSearchPredicateListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin class field search predicate list")
    public List<TwinClassFieldSearchPredicateDTOv1> twinClassFieldSearchPredicates;
}
