package org.twins.face.dto.rest.widget.wt005;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT005AccordionItemV1")
public class FaceWT005AccordionItemDTOv1 {
    @Schema(description = "item id", example = DTOExamples.FACE_ID)
    public UUID id;

    @Schema(description = "locale")
    public String locale;

    @Schema(description = "label for header")
    public String label;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT005Id;
}
