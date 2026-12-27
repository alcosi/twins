package org.twins.face.dto.rest.widget.wt006;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@Schema(name = "FaceConfigWT006v2", description = "Twin single field view/edit widget")
public class FaceConfigWT006DTOv2 extends FaceConfigWidgetDTOv1 {

    @Schema(description = "widget label")
    public String label;

    @Schema(description = "style classes")
    public String styleClasses;

    @Schema(description = "twin fields")
    @RenderedConfig
    public List<FaceConfigWT006FieldDTOv1> fields;

    @Schema(description = "twin class field search id, selecting the widget field set")
    public UUID twinClassFieldSearchId;

    @Schema(description = "twin class field search named params values — the ready-to-re-send field search context: the FE passes this map as params without changes; the pointed twin and its class are already applied here by the backend")
    public Map<String, String> twinClassFieldSearchParams;
}
