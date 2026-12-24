package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "DataListOptionSearchPredicateCountRsV1")
public class DataListOptionSearchPredicateCountRsDTOv1 extends Response {
    @Schema(description = "data list option search predicates count matching the search")
    public Long count;
}
