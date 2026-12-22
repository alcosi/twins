package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT001FilterFormV1")
public class FaceWT001FilterFormDTOv1 {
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
    public List<FaceWT001FilterFormFieldDTOv1> fields;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT001Id;

    @Schema(description = "true => the form is listed among the top-level filterForms of the widget (a root); false => the form " +
            "is reached only as the chainFilterForm of a field. Independent of the chain binding: a root can be the " +
            "chain form of several fields at the same time (raw config for the admin area, mapped only in MANAGED face mode)")
    public Boolean root;

    @Schema(description = "twin pointer validator rule id, selecting this form among variants (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
}
