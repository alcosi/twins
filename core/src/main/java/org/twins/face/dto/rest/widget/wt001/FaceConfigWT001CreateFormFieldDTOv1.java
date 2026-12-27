package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldMode;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT001CreateFormFieldV1")
public class FaceConfigWT001CreateFormFieldDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "label (i18n); when null the client falls back to the twin class field name")
    public String label;

    @Schema(description = "order")
    public Integer order;

    @Schema(description = "twin class field id (key in the fields map of the create call)")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;

    @Schema(description = "true when the twin class field is required or the form forces it to be required " +
            "(static flag: class field required flag or force_required of the form; rule-based required is not evaluated)")
    public boolean required;

    @Schema(description = "preset value in the same string format as twin field values " +
            "(ids for reference types, ISO date string, true/false, i18n JSON). " +
            "Null when the form defines no preset or the preset initializer failed (the server logs the error)")
    public String presetValue;

    @Schema(description = "how the client uses the field on create. HIDDEN - not rendered, presetValue is sent as is; " +
            "EDITABLE - rendered as an input, the value is sent (prefilled with presetValue when there is one); " +
            "TRANSIENT - rendered read-only with its presetValue, not sent; " +
            "IMMUTABLE - rendered read-only (locked) with its presetValue, which is sent as is. " +
            "Effective value: whatever is configured, a field the current user has no right to edit arrives as TRANSIENT " +
            "(a value sent for such a field would be rejected by the create API). Restricts the client only: " +
            "the server does not enforce the mode on create")
    public FaceWT001CreateFormFieldMode mode;

    @Schema(description = "pre-configured search id, narrowing the dropdown options of the field " +
            "(abstract reference: twin_search / user_search / data_list_option_search - resolved by the field type; " +
            "null for scalar fields and for fields the user fills freely). " +
            "No server-side integrity check is possible: if the referenced search was deleted or its type does not " +
            "match the field, the client MUST degrade gracefully (fall back to an unrestricted search), not fail")
    public UUID searchId;

    @Schema(description = "the params of the field's dropdown search: the values collected from the field's " +
            "configured search context for the current request twin - re-send as the params of the search call as is; " +
            "empty when the field configures no search context")
    public Map<String, String> searchParams;

    @Schema(description = "chain create form bound to this field (the \"+ create\" affordance on the field): " +
            "the twin created through the chain form is sent as the value of exactly this field, so no client-side " +
            "matching of a form to a field is needed (e.g. creating a task, the needed project is missing - create " +
            "the project through the chain form, then create the task). A full form config (fields with presets " +
            "and effective modes); a chain, not a tree: a field of the chain form can carry a " +
            "chainCreateForm of its own. A chain form whose variant rule is not valid for the twin is not sent. " +
            "The binding is only correct when the twin class field points to a twin (works by a link) of the " +
            "chain form's twin class. Null when the field has no chain form bound or the bound form's variant " +
            "rule is not valid for the twin. A binding to the base_head field row creates the head itself " +
            "(\"+ create\" for the head) - the created twin is then sent as headTwinId of the create call")
    @RenderedConfig
    public FaceConfigWT001CreateFormDTOv1 chainCreateForm;

    @Schema(description = "chain filter form bound to this field (the filter panel narrowing the dropdown options " +
            "of the field - a field the user picks a twin for, e.g. choosing the project in a create task form, " +
            "the panel offers the project class fields to filter the options by). A full filter form config " +
            "(fields of the linked twin class, each with its own chainFilterForm). The same filter form can " +
            "narrow several fields and be a top-level filterForms panel of the widget at the same time. " +
            "Null when the field has no filter form bound or the bound form's variant rule is not valid for the twin")
    @RenderedConfig
    public FaceConfigWT001FilterFormDTOv1 chainFilterForm;

    @Schema(description = "parent create form config id")
    public UUID faceWT001CreateFormId;
}
