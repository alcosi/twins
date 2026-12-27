package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.face.enums.widget.FaceWT001ColumnVisibility;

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
            + "interpreted per field type; null = the default rendering for the field type")
    public String displayMode;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "column visibility: SHOW — visible by default, HIDE — hidden until the user turns it on, "
            + "PIN — visible and stays in place during horizontal scrolling")
    public FaceWT001ColumnVisibility visibility;

    /**
     * @deprecated replaced by {@link #visibility}; kept for old clients — true when visibility is SHOW or PIN.
     */
    @Deprecated
    @Schema(description = "deprecated: replaced by visibility — true when SHOW or PIN, false when HIDE")
    public Boolean showByDefault;

    @Schema(description = "parent widget config id")
    public UUID faceWT001Id;
}
