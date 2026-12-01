package org.twins.face.dto.rest.widget.wt007;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinflow.TwinflowTransitionBaseDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT007ButtonV1")
public class FaceWT007ButtonDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label")
    public String label;

    // stored in RelatedObjectsDTOv1.transitionsMap, hence the base type (TwinTransitionViewDTOv1 is not a map key)
    @RelatedObject(type = TwinflowTransitionBaseDTOv1.class, name = "twinTransition")
    @Schema(description = "twinflow transition id")
    public UUID transitionId;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "Icon url. Might be relative")
    public String icon;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "is showing needed when button inactive")
    public Boolean showWhenInactive;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT007Id;

    @Schema(description = "twin pointer validator rule id (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;

    @Schema(description = "icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
