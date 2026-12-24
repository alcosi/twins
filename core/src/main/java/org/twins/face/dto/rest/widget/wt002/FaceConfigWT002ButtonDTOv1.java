package org.twins.face.dto.rest.widget.wt002;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT002ButtonV1")
public class FaceConfigWT002ButtonDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "uniq key")
    public String key;

    @Schema(description = "label")
    public String label;

    @Schema(description = "widget layout")
    public Set<String> styleClasses;

    @Schema(description = "face modal id")
    @RelatedObject(type = FaceDTOv1.class, name = "modalFace")
    public UUID modalFaceId;

    @Schema(description = "parent widget config id")
    public UUID faceWT002Id;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object")
    public String icon;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
