package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerDTOv1;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceNB001BreadcrumbsItemV1", description = "NB001 breadcrumbs item config")
public class FaceNB001BreadcrumbsItemDTOv1 {

    @Schema(description = "id")
    private UUID id;

    @Schema(description = "order")
    private Integer order;

    @Schema(description = "twin id")
    private UUID twinId;

    @Schema(description = "label")
    private String label;

    @Schema(description = "icon url")
    private String iconUrl;

    @Schema(description = "parent config id (mapped only in MANAGED face mode)")
    private UUID faceNB001BreadcrumbsId;

    @Schema(description = "target twin pointer id - the twin the user navigates to on click (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerDTOv1.class, name = "targetTwinPointer")
    private UUID targetTwinPointerId;

    @Schema(description = "icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    private UUID iconResourceId;
}
