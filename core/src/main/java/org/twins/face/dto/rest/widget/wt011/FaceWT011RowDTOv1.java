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
@Schema(name = "FaceWT011RowV1")
public class FaceWT011RowDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "order among sibling rows, smaller values first")
    public Integer order;

    @Schema(description = "fields may wrap to a new visual line on narrow screens; false = the row always stays on one line")
    public Boolean allowWrap;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;

    @Schema(description = "row fields, sorted by order")
    @RenderedConfig
    public List<FaceWT011FieldDTOv1> fields;

    @Schema(description = "parent section id (mapped only in MANAGED face mode)")
    public UUID faceWT011SectionId;

    @Schema(description = "twin pointer validator rule id, selecting this row among siblings (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
}
