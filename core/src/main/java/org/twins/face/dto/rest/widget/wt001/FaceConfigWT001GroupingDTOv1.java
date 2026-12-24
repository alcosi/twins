package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT001GroupingV1")
public class FaceConfigWT001GroupingDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label")
    public String label;

    @Schema(description = "twin class field id, available for row grouping")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;

    @Schema(description = "how the group's caption — the grouped value — is rendered; the vocabulary is "
            + "client-defined, interpreted per field type; null = the default rendering for the field type")
    public String displayMode;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "the grouping is pre-applied on widget load")
    public Boolean byDefault;

    @Schema(description = "parent widget config id")
    public UUID faceWT001Id;
}
