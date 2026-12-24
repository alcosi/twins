package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;

import java.util.List;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigNB001v1")
public class FaceConfigNB001DTOv1 extends FaceDTOv1 {
    @Schema(description = "label for admin area menu")
    public String adminAreaLabel;

    @Schema(description = "label for user area menu")
    public String userAreaLabel;

    @Schema(description = "menu items list")
    @RenderedConfig
    public List<FaceConfigNB001MenuItemDTOv1> userAreaMenuItems;

    @Schema(description = "breadcrumbs items for the current twin (mapped when the twinId request param is given); " +
            "null when no breadcrumbs variant applies to the twin")
    @RenderedConfig
    public List<FaceConfigNB001BreadcrumbsItemDTOv1> breadcrumbs;

    @Schema(description = "menu item to highlight for the current twin (mapped together with breadcrumbs); " +
            "when null the FE falls back to matching menu item targetTwinId against breadcrumbs twinIds")
    public UUID activeMenuItemId;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use adminAreaIconResourceId with the iconResource related object")
    public String adminAreaIcon;

    @Schema(description = "admin area icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "adminAreaIconResource")
    public UUID adminAreaIconResourceId;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use userAreaIconResourceId with the iconResource related object")
    public String userAreaIcon;

    @Schema(description = "user area icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "userAreaIconResource")
    public UUID userAreaIconResourceId;
}
