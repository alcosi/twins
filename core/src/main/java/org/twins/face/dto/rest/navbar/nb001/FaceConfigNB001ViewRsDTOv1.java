package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FaceConfigNB001ViewRsV1")
public class FaceConfigNB001ViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "navbar config: menu items, breadcrumbs for the current twin (twinId request param)")
    public FaceConfigNB001DTOv1 navbar;
}
