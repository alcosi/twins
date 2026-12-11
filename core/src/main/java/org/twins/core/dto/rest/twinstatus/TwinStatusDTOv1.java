package org.twins.core.dto.rest.twinstatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassDTOv1;
import org.twins.core.enums.status.StatusType;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name =  "TwinStatusV1")
public class TwinStatusDTOv1 {
    @Schema(description = "uuid", example = DTOExamples.TWIN_STATUS_ID)
    public UUID id;

    @Schema(description = "key within the domain")
    public String key;

    @Schema(description = "name")
    public String name;

    @Schema(description = "description")
    public String description;

    @Schema(description = "Icon dark uri")
    public String iconDark;

    @Schema(description = "Icon light uri")
    public String iconLight;

    @RelatedObject(type = ResourceDTOv1.class, name = "iconLightResource")
    @Schema(description = "icon light resource id (MANAGED mode only)")
    public UUID iconLightResourceId;

    @RelatedObject(type = ResourceDTOv1.class, name = "iconDarkResource")
    @Schema(description = "icon dark resource id (MANAGED mode only)")
    public UUID iconDarkResourceId;

    @Schema(description = "background color hex", example = DTOExamples.COLOR_HEX)
    public String backgroundColor;

    @Schema(description = "font color hex", example = DTOExamples.COLOR_HEX)
    public String fontColor;

    @Schema(description = "is inheritable", example = "")
    public Boolean inheritable;

    @Schema(description = "twin class", example = DTOExamples.TWIN_CLASS_ID)
    @RelatedObject(type = TwinClassDTOv1.class, name = "twinClass")
    public UUID twinClassId;

    @Schema(description = "type")
    public StatusType type;
}
