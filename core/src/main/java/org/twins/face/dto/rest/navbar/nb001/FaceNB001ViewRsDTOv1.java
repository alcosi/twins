package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

import java.util.List;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FaceNB001ViewRsV1")
public class FaceNB001ViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "navbar details (mapped when includeMenu=true)")
    public FaceNB001DTOv1 navbar;

    @Schema(description = "breadcrumbs items for the requested twin (mapped when twinId is given)")
    public List<FaceNB001BreadcrumbsItemDTOv1> breadcrumbs;

    @Schema(description = "menu item to highlight for the requested twin (mapped when twinId is given); " +
            "when null the FE falls back to matching menu item targetTwinId against breadcrumbs twinIds")
    public UUID activeMenuItemId;
}
