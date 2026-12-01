package org.twins.face.dto.rest.widget.wt003;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerDTOv1;
import org.twins.face.dao.widget.wt003.FaceWT003Level;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
public class FaceWT003DTOv1 extends FaceWidgetDTOv1 {
    @Schema(description = "level (info, warn, etc.)")
    public FaceWT003Level level;

    @Schema(description = "title")
    public String title;

    @Schema(description = "message")
    public String message;

    @Schema(description = "icon")
    public String icon;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;

    @Schema(description = "twin pointer id, resolving the twin for field.value substitutions (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerDTOv1.class, name = "substitutionFromTwinPointer")
    public UUID substitutionFromTwinPointerId;

    @Schema(description = "twin class field id, used for title substitutions (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "titleSubstitutionTwinClassField")
    public UUID titleSubstitutionTwinClassFieldId;

    @Schema(description = "twin class field id, used for message substitutions (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "messageSubstitutionTwinClassField")
    public UUID messageSubstitutionTwinClassFieldId;
}
