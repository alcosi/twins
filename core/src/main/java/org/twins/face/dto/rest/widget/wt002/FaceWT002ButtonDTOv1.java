package org.twins.face.dto.rest.widget.wt002;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT002ButtonV1")
public class FaceWT002ButtonDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "uniq key")
    public String key;

    @Schema(description = "label")
    public String label;

    @Schema(description = "Icon url. Might be relative")
    public String icon;

    @Schema(description = "widget layout")
    public Set<String> styleClasses;

    @Schema(description = "face modal id")
    @RelatedObject(type = FaceDTOv1.class, name = "modalFace")
    public UUID modalFaceId;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT002Id;

    @Schema(description = "twin pointer validator rule id, selecting this button among variants (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;

    @Schema(description = "icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
