package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinStatusSearchConfigListRsV1")
public class TwinStatusSearchConfigListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin status search config list")
    public List<TwinStatusSearchConfigDTOv1> twinStatusSearchConfigs;
}
