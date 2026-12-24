package org.twins.face.dto.rest.widget.wt009;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@Schema(name = "FaceConfigWT009v1")
public class FaceConfigWT009DTOv1 extends FaceConfigWidgetDTOv1 {

    @Schema(description = "twin action")
    private List<FaceConfigWT009ActionDTOv1> actions;
}
