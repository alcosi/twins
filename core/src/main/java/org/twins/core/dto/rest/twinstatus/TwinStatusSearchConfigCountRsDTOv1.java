package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinStatusSearchConfigCountRsV1")
public class TwinStatusSearchConfigCountRsDTOv1 extends Response {
    @Schema(description = "twin status search configs count matching the search")
    public Long count;
}
