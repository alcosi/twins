package org.twins.face.dto.rest.widget.wt006;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@Schema(name = "FaceWT006v2", description = "Twin single field view/edit widget")
public class FaceWT006DTOv2 extends FaceWidgetDTOv1 {

    @Schema(description = "widget label")
    public String label;

    @Schema(description = "style classes")
    public String styleClasses;

    @Schema(description = "twin fields")
    @RenderedConfig
    public List<FaceWT006FieldDTOv1> fields;

    @Schema(description = "twin class field search id, selecting the widget field set (mapped only in MANAGED face mode)")
    public UUID twinClassFieldSearchId;

    @Schema(description = "featurer id of the editable-field filter (mapped only in MANAGED face mode)")
    public Integer fieldFilterFeaturerId;

    @Schema(description = "featurer params of the editable-field filter (mapped only in MANAGED face mode)")
    public HashMap<String, String> fieldFilterParams;
}
