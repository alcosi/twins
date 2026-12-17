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
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceNB001MenuItemV1")
public class FaceNB001MenuItemDTOv1 {
    @Schema(description = "item id", example = DTOExamples.FACE_ID)
    public UUID id;

    @Schema(description = "UI label for item")
    public String label;

    @Schema(description = "description")
    public String description;

    @Schema(description = "item is not selectable")
    public boolean disabled;

    @Schema(description = "Icon url. Might be relative")
    public String icon;

    @RelatedObject(type = PermissionDTOv1.class, name = "permission")
    @Schema(description = "permission id")
    public UUID guardedByPermissionId;

    @Schema(description = "parent face menu item id")
    public UUID parentFaceMenuItemId;

    @Schema(description = "children")
    @RenderedConfig
    public List<FaceNB001MenuItemDTOv1> children;

    @RelatedObject(type = TwinDTOv2.class, name = "targetTwin")
    @Schema(description = "target twin id - the twin DTO (with mainAlias, FE builds the navigation link from it) rides the related objects")
    private UUID targetTwinId;

    @Schema(description = "saved twin search id for the counter badge", example = DTOExamples.SEARCH_ID)
    public UUID counterTwinSearchId;

    @Schema(description = "when true and no counterTwinSearchId is set, the counter badge is computed as the sum of direct children counters (no extra search execution)")
    public boolean counterAggregate;

    @Schema(description = "twins count matching the saved search; filled only when counterTwinSearchId is set or counterAggregate is true")
    public Long counter;

    @Schema(description = "display order among siblings, smaller values are shown first")
    public Integer order;

    @Schema(description = "owning navbar config variant row id (mapped only in MANAGED face mode)")
    public UUID faceNB001Id;

    @Schema(description = "icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
