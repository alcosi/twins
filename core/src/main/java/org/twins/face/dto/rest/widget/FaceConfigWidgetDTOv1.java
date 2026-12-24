package org.twins.face.dto.rest.widget;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twin.TwinDTOv2;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWidgetV1", description = "Widget basic dto")
public abstract class FaceConfigWidgetDTOv1 extends FaceDTOv1 {
    @RelatedObject(type = TwinDTOv2.class, name = "pointedTwin")
    @Schema(description = "an id of twin, for which current config is pointed. " +
            "It can bu useful when we want to display widget witch some head twin data on current twin page. ")
    public UUID pointedTwinId;
}
