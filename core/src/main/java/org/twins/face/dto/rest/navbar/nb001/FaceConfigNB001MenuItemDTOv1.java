package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.permission.PermissionDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twin.TwinDTOv2;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigNB001MenuItemV1")
public class FaceConfigNB001MenuItemDTOv1 {
    @Schema(description = "item id", example = DTOExamples.FACE_ID)
    public UUID id;

    @Schema(description = "UI label for item")
    public String label;

    @Schema(description = "description")
    public String description;

    @Schema(description = "item is not selectable")
    public boolean disabled;

    @RelatedObject(type = PermissionDTOv1.class, name = "permission")
    @Schema(description = "permission id")
    public UUID guardedByPermissionId;

    @Schema(description = "parent face menu item id")
    public UUID parentFaceMenuItemId;

    @Schema(description = "children")
    @RenderedConfig
    public List<FaceConfigNB001MenuItemDTOv1> children;

    @RelatedObject(type = TwinDTOv2.class, name = "targetTwin")
    @Schema(description = "target twin id - the twin DTO (with mainAlias, FE builds the navigation link from it) rides the related objects")
    private UUID targetTwinId;

    @Schema(description = "saved twin search id for the counter badge", example = DTOExamples.SEARCH_ID)
    public UUID counterTwinSearchId;

    @Schema(description = "the params of the counter badge search: the values collected from the item's configured " +
            "search context for the current request twin - the backend counts the badge with the same params; " +
            "re-send the map as the params of the twin search call to recount a single badge; " +
            "empty when the item configures no search context")
    public Map<String, String> counterTwinSearchParams;

    @Schema(description = "twins count matching the saved search; null when the item has no own search and no aggregate")
    public Long counter;

    @Schema(description = "display order among siblings, smaller values are shown first")
    public Integer order;

    @Schema(description = "owning navbar config variant row id")
    public UUID faceNB001Id;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object")
    public String icon;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
