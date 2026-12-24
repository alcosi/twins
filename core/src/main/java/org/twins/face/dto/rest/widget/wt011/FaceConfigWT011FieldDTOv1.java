package org.twins.face.dto.rest.widget.wt011;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT011FieldV1")
public class FaceConfigWT011FieldDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "twin class field id; the field descriptor (including editability) ships in relatedObjects")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;

    @Schema(description = "how the field's value is rendered inside the widget; the vocabulary is client-defined, "
            + "interpreted per field type (e.g. a link field by the linked twin's name or by its main alias); "
            + "null = the default rendering for the field type")
    public String displayMode;

    @Schema(description = "label override; falls back to the twin class field's own label")
    public String label;

    @Schema(description = "order among sibling fields, smaller values first")
    public Integer order;

    @Schema(description = "relative width inside the row (flex-grow semantics: width = weight / sum of sibling weights)")
    public Integer widthWeight;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "parent row id")
    public UUID faceWT011RowId;

}
