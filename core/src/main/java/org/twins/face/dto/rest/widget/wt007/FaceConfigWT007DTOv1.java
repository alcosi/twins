package org.twins.face.dto.rest.widget.wt007;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT007v1")
public class FaceConfigWT007DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "twins of given twin class id")
    public boolean glue;

    @Schema(description = "twins of given twin class id")
    public boolean alignVertical;

    @Schema(description = "searchId")
    public UUID searchId;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "show given columns from table and filter")
    @RenderedConfig
    public List<FaceConfigWT007ButtonDTOv1> buttons;
}
