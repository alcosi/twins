package org.twins.face.dto.rest.page.pg002;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigPG002TabWidgetV1")
public class FaceConfigPG002TabWidgetDTOv1 {
    @Schema(description = "uniq id", example = DTOExamples.FACE_ID)
    public UUID id;

    @Schema(description = "page layout")
    public Set<String> styleClasses;

    @Schema(description = "is widget active")
    public Boolean active;

    @RelatedObject(type = FaceDTOv1.class, name = "widgetFace")
    @Schema(description = "widget face pointer")
    public UUID widgetFaceId;

    @Schema(description = "parent tab config id")
    public UUID facePG002TabId;
}
