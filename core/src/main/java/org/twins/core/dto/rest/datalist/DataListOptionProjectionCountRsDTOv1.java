package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "DataListOptionProjectionCountRsV1")
public class DataListOptionProjectionCountRsDTOv1 extends Response {
    @Schema(description = "data list option projections count matching the search")
    public Long count;
}
