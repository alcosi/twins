package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;

import java.util.List;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "FaceNB001v1")
public class FaceNB001DTOv1 extends FaceDTOv1 {
    @Schema(description = "label for admin area menu")
    public String adminAreaLabel;

    @Schema(description = "Icon for admin area menu")
    public String adminAreaIcon;

    @Schema(description = "label for user area menu")
    public String userAreaLabel;

    @Schema(description = "Icon for user area menu")
    public String userAreaIcon;

    @Schema(description = "menu items list")
    public List<FaceNB001MenuItemDTOv1> userAreaMenuItems;

    @Schema(description = "breadcrumbs items for the current twin (mapped when showFaceNB001BreadcrumbsCollectionMode=SHOW " +
            "and the twinId request param is given); null when no breadcrumbs variant applies to the twin")
    public List<FaceNB001BreadcrumbsItemDTOv1> breadcrumbs;

    @Schema(description = "menu item to highlight for the current twin (mapped together with breadcrumbs); " +
            "when null the FE falls back to matching menu item targetTwinId against breadcrumbs twinIds")
    public UUID activeMenuItemId;

    @Schema(description = "all breadcrumbs config variants (mapped only in MANAGED face mode)")
    public List<FaceNB001BreadcrumbsDTOv1> breadcrumbsVariants;

    @Schema(description = "admin area icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "adminAreaIconResource")
    public UUID adminAreaIconResourceId;

    @Schema(description = "user area icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "userAreaIconResource")
    public UUID userAreaIconResourceId;
}
