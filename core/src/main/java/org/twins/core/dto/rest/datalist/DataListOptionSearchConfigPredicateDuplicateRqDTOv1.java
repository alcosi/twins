package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "DataListOptionSearchConfigPredicateDuplicateRqV1")
public class DataListOptionSearchConfigPredicateDuplicateRqDTOv1 extends Request {
    @Valid
    @Size(min = 1, max = 50)
    @Schema(description = "duplicates list")
    public List<DataListOptionSearchConfigPredicateDuplicateDTOv1> duplicates;
}
