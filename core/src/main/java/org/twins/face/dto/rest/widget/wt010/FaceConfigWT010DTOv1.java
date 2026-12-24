package org.twins.face.dto.rest.widget.wt010;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT010v1")
public class FaceConfigWT010DTOv1 extends FaceConfigWidgetDTOv1 {

    @Schema(description = "twin class search id")
    public UUID twinClassSearchId;

    @Schema(description = "Search named params values")
    public Map<String, String> twinClassSearchParams;

    @Schema(description = "class selector label")
    public String classSelectorLabel;

    @Schema(description = "save button label")
    public String saveChangesLabel;

    @Schema(description = "label")
    public String label;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object")
    public String iconUrl;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
