package org.twins.face.dto.rest.widget.wt003;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;
import org.twins.face.enums.widget.FaceWT003Level;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
public class FaceConfigWT003DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "level (info, warn, etc.)")
    public FaceWT003Level level;

    @Schema(description = "title")
    public String title;

    @Schema(description = "message")
    public String message;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object")
    public String icon;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;

    @Schema(description = "twin class field id, used for title substitutions")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "titleSubstitutionTwinClassField")
    public UUID titleSubstitutionTwinClassFieldId;

    @Schema(description = "twin class field id, used for message substitutions")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "messageSubstitutionTwinClassField")
    public UUID messageSubstitutionTwinClassFieldId;
}
