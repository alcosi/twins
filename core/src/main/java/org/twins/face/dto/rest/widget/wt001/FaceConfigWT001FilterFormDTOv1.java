package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;

import java.util.List;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT001FilterFormV1")
public class FaceConfigWT001FilterFormDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label (i18n)")
    public String label;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "fields of the filter form: the variants valid for the twin, sorted by order. " +
            "A field bound to a chain filter form carries it as its chainFilterForm, except when the bound " +
            "form's variant rule is not valid for the twin")
    @RenderedConfig
    public List<FaceConfigWT001FilterFormFieldDTOv1> fields;

    @Schema(description = "parent widget config id")
    public UUID faceWT001Id;
}
