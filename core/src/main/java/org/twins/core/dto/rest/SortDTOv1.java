package org.twins.core.dto.rest;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.enums.SortDirection;

@Data
@Accessors(chain = true)
@Schema(name = "SortV1")
public abstract class SortDTOv1 {
    // Backward compatibility with pre-TWINS-953 clients: the field was renamed from "direction" to "sortDirection",
    // and Jackson silently ignores unknown properties otherwise (FAIL_ON_UNKNOWN_PROPERTIES is not enabled).
    @JsonAlias("direction")
    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
