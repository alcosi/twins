package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twin.TwinDTOv2;
import org.twins.core.dto.rest.twinclass.TwinClassDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerDTOv1;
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

    @Schema(description = "twin to send as headTwinId on create: the twin of the form head pointer. " +
            "Null when the form has no head pointer, the pointer resolves to no twin or the twin class requires no head. " +
            "In grouped mode the client sends the group twin instead")
    @RelatedObject(type = TwinDTOv2.class, name = "headTwin")
    public UUID headTwinId;

    @Schema(description = "parent create form id — the form this cascade form is opened from; null for top-level " +
            "forms (they are the entries of the top-level createForms list). The form itself is not present in the " +
            "top-level list — it arrives only as a child of its parent form")
    public UUID parentFaceWT001CreateFormId;

    @Schema(description = "fields of the create form: the variants valid for the twin, sorted by order. " +
            "Sent regardless of the rights of the current user on the fields — see mode of a field")
    @RenderedConfig
    public List<FaceWT001CreateFormFieldDTOv1> fields;

    @Schema(description = "cascade create forms opened from this form (the face_nb001_menu_item children pattern): " +
            "for a field of this form whose twin class field points to a twin of the child form's twin class (works " +
            "by a link), the client may offer creating that twin right from this form and then send it as the value " +
            "of the field (e.g. creating a task, the needed project is missing - create the project from the child " +
            "form, then create the task). The children are full form configs (fields with presets and effective " +
            "modes, headTwinId) and can carry children of their own; a child whose variant rule is not valid for " +
            "the twin is not sent. Null when the form opens no cascade forms")
    @RenderedConfig
    public List<FaceWT001CreateFormDTOv1> children;

    @Schema(description = "parent widget config id (mapped only in MANAGED face mode)")
    public UUID faceWT001Id;

    @Schema(description = "twin pointer validator rule id, selecting this form among variants (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;

    @Schema(description = "twin pointer id the head twin is taken from (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerDTOv1.class, name = "headTwinPointer")
    public UUID headTwinPointerId;
}
