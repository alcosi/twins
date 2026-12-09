package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchConfigPredicateCountRqV1")
public class DataListOptionSearchConfigPredicateCountRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public DataListOptionSearchConfigPredicateSearchDTOv1 search;
}
