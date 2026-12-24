package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassSearchConfigListRsV1")
public class TwinClassSearchConfigListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin class search config list")
    public List<TwinClassSearchConfigDTOv1> twinClassSearchConfigs;
}
