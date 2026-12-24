package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchPredicateViewRsV1")
public class DataListOptionSearchPredicateViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - data list option search predicate")
    public DataListOptionSearchPredicateDTOv1 dataListOptionSearchPredicate;
}
