package org.twins.core.dto.rest.factory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "FactoryBranchCountRqV1")
public class FactoryBranchCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public FactoryBranchSearchDTOv1 search;
}
