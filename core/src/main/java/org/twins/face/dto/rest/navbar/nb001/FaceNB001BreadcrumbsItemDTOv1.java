package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twin.TwinDTOv2;
import org.twins.core.dto.rest.twinpointer.TwinPointerDTOv1;

import java.util.HashMap;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceNB001BreadcrumbsItemV1", description = "NB001 breadcrumbs item config")
public class FaceNB001BreadcrumbsItemDTOv1 {

    @Schema(description = "id")
    private UUID id;

    @Schema(description = "order")
    private Integer order;

    @RelatedObject(type = TwinDTOv2.class, name = "targetTwin")
    @Schema(description = "link target twin id - the twin DTO (with mainAlias, FE builds the link from it) rides the related objects")
    private UUID targetTwinId;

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

    @Schema(description = "label i18n id - static label, used when no stringifier is set or it returns null (mapped only in MANAGED face mode)")
    private UUID labelI18nId;

    @Schema(description = "stringifier featurer id - derives the label from the target twin (mapped only in MANAGED face mode)")
    private Integer stringifierFeaturerId;

    @Schema(description = "stringifier featurer params (mapped only in MANAGED face mode)")
    private HashMap<String, String> stringifierParams;
}
