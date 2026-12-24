package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twin.TwinDTOv2;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigNB001BreadcrumbsItemV1", description = "NB001 breadcrumbs item config")
public class FaceConfigNB001BreadcrumbsItemDTOv1 {

    @Schema(description = "id")
    private UUID id;

    @Schema(description = "order")
    private Integer order;

    @RelatedObject(type = TwinDTOv2.class, name = "targetTwin")
    @Schema(description = "link target twin id - the twin DTO (with mainAlias, FE builds the link from it) rides the related objects")
    private UUID targetTwinId;

    @Schema(description = "label")
    private String label;

    @Schema(description = "parent config id")
    private UUID faceNB001BreadcrumbsId;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object")
    private String iconUrl;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    private UUID iconResourceId;
}
