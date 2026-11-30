package org.twins.core.dto.rest.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DomainBusinessAccountCountRqV1")
public class DomainBusinessAccountCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public DomainBusinessAccountSearchDTOv1 search;
}
