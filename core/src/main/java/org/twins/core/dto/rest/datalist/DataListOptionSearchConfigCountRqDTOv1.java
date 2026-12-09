package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchConfigCountRqV1")
public class DataListOptionSearchConfigCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public DataListOptionSearchConfigSearchDTOv1 search;
}
