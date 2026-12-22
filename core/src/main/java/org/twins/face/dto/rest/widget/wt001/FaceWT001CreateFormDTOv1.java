package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twin.TwinDTOv2;
import org.twins.core.dto.rest.twinclass.TwinClassDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT001CreateFormV1")
public class FaceWT001CreateFormDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label (i18n); when null the client falls back to the twin class name")
    public String label;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "twin class of the created twin (classId of the create call)")
    @RelatedObject(type = TwinClassDTOv1.class, name = "twinClass")
    public UUID twinClassId;

    @Schema(description = "twin to send as headTwinId on create: the head of the form draft twin. " +
            "Null when the form configures no head, the head pointer resolves to no twin or the twin class requires no head. " +
            "In grouped mode the client sends the group twin instead")
    @RelatedObject(type = TwinDTOv2.class, name = "headTwin")
    public UUID headTwinId;

    @Schema(description = "fields of the create form: the variants valid for the twin, sorted by order. " +
            "Sent regardless of the rights of the current user on the fields — see mode of a field. " +
            "The head of the created twin travels as the field row on the system field base_head " +
            "(twinClassFieldId = 00000000-0000-0000-0011-000000000009) — a configured row with the RootTwin " +
            "initializer and the row's root twin pointer: its presetValue is the head twin to send as " +
            "headTwinId on create (in grouped mode the client sends the group twin instead); the row's " +
            "mode / searchId / chainCreateForm are the regular field row config. A field bound to a chain " +
            "create form carries it as its chainCreateForm, except when the bound form's variant rule is " +
            "not valid for the twin (then chainCreateForm is null)")
    @RenderedConfig
    public List<FaceWT001CreateFormFieldDTOv1> fields;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT001Id;

    @Schema(description = "the create form field this form is the chain create form of (the \"+ create\" " +
            "affordance of the field; the binding is stored on the form). Null => a top-level create form of " +
            "the widget (mapped only in MANAGED face mode)")
    public UUID chainFaceWT001CreateFormFieldId;

    @Schema(description = "twin pointer validator rule id, selecting this form among variants (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
}
