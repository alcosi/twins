package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchAliasListRsV1")
public class TwinSearchAliasListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - twin search alias list")
    public List<TwinSearchAliasDTOv1> twinSearchAliases;
}
