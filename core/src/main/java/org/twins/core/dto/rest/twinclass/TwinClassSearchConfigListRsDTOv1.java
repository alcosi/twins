package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinClassSearchConfigListRsV1")
public class TwinClassSearchConfigListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "configured searches list")
    public List<TwinClassSearchConfigDTOv1> searches;
}
