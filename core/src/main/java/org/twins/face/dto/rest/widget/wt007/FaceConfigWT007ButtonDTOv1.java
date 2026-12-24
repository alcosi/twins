package org.twins.face.dto.rest.widget.wt007;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinflow.TwinflowTransitionBaseDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT007ButtonV1")
public class FaceConfigWT007ButtonDTOv1 {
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

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "is showing needed when button inactive")
    public Boolean showWhenInactive;

    @Schema(description = "parent widget config id")
    public UUID faceWT007Id;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object")
    public String icon;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
