package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinSearchConfigCountRsV1")
public class TwinSearchConfigCountRsDTOv1 extends Response {
    @Schema(description = "twin search configs count matching the search")
    public Long count;
}
