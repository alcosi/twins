package org.twins.face.dto.rest.widget.wt011;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT011SectionV1")
public class FaceWT011SectionDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "optional section header")
    public String label;

    @Schema(description = "order among sibling sections, smaller values first")
    public Integer order;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "section rows, sorted by order")
    @RenderedConfig
    public List<FaceWT011RowDTOv1> rows;

    @Schema(description = "parent column id (mapped only in MANAGED face mode)")
    public UUID faceWT011ColumnId;

    @Schema(description = "twin pointer validator rule id, selecting this section among siblings (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
}
