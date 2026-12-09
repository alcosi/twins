package org.twins.core.dto.rest;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * Base class for all {@code *CountRsDTOv1} responses: a single count of rows matching the search.
 */
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "CountRsV1")
public class CountRsDTOv1 extends Response {
    @Schema(description = "Rows count matching the search")
    public Long count;
}
