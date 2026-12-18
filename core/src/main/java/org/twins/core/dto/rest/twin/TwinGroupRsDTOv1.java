package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseGroupDTOv1;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinGroupRsV1")
public class TwinGroupRsDTOv1 extends ResponseGroupDTOv1 {
    @Schema(description = "Count results grouped by requested fields")
    public List<TwinGroupDTOv1> groups;
}
