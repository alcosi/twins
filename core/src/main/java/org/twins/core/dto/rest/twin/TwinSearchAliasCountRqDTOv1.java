package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchAliasCountRqV1")
public class TwinSearchAliasCountRqDTOv1 extends Request {
    @Schema(description = "search params")
    public TwinSearchAliasSearchDTOv1 search;
}
