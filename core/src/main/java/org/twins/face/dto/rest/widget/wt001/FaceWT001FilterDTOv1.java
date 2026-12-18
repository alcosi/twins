package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT001FilterV1")
public class FaceWT001FilterDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label")
    public String label;

    @Schema(description = "twin class field id, available in the filter panel")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "pre-configured search id, narrowing the filter dropdown options " +
            "(abstract reference: twin_search / user_search / data_list_option_search — resolved by the field type; null for scalar fields). " +
            "No server-side integrity check is possible: if the referenced search was deleted or its type does not match the field, " +
            "the client MUST degrade gracefully (fall back to an unrestricted search), not fail")
    public UUID searchId;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT001Id;

    @Schema(description = "twin pointer validator rule id, selecting this filter among variants (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
}
