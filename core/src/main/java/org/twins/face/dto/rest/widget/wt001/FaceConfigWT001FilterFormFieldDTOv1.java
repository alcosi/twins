package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT001FilterFormFieldV1")
public class FaceConfigWT001FilterFormFieldDTOv1 {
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

    @Schema(description = "the params of the field's dropdown search: the values collected from the field's " +
            "configured search context for the current request twin — re-send as the params of the search call as is; " +
            "empty when the field configures no search context")
    public Map<String, String> searchParams;

    @Schema(description = "chain filter form bound to this field: the panel that narrows the dropdown of a link " +
            "field. A full form config (fields of the linked twin class). A chain, not a tree: a field of the " +
            "chain form can carry a chainFilterForm of its own. A chain form whose variant rule is not valid " +
            "for the twin is not sent. Null when the field has no chain form bound")
    @RenderedConfig
    public FaceConfigWT001FilterFormDTOv1 chainFilterForm;

    @Schema(description = "parent filter form config id")
    public UUID faceWT001FilterFormId;
}
