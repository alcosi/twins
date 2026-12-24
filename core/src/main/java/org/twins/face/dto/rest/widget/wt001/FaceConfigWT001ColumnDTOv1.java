package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT001ColumnV1")
public class FaceConfigWT001ColumnDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label")
    public String label;

    @Schema(description = "twin class field id")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;

    @Schema(description = "how the field's value is rendered inside the widget; the vocabulary is client-defined, "
            + "interpreted per field type (e.g. a link field by the linked twin's name or by its main alias); "
            + "null = the default rendering for the field type")
    public String displayMode;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "show by default")
    public Boolean showByDefault;

    @Schema(description = "parent widget config id")
    public UUID faceWT001Id;
}
