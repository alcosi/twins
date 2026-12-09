package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "DataListOptionSearchConfigPredicateListRsV1")
public class DataListOptionSearchConfigPredicateListRsDTOv1 extends Response {
    @Schema(description = "predicates list")
    public List<DataListOptionSearchConfigPredicateDTOv1> predicates;
}
