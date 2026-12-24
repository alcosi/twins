package org.twins.face.dto.rest.widget.wt011;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.List;
import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FaceConfigWT011v1")
public class FaceConfigWT011DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "widget key")
    public String key;

    @Schema(description = "form title")
    public String label;

    @Schema(description = "submit button label (edit mode only), empty falls back to FE default")
    public String submitLabel;

    @Schema(description = "cancel button label (edit mode only), empty falls back to FE default")
    public String cancelLabel;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "form columns, sorted by order")
    @RenderedConfig
    public List<FaceConfigWT011ColumnDTOv1> columns;
}
