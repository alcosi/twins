package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceWT001CreateFormFieldV1")
public class FaceWT001CreateFormFieldDTOv1 {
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

    @Schema(description = "false when the user must not change the value: the form field is configured as not editable " +
            "or is hidden (visible = false). Restricts the user only: the client still sends the value on create")
    public boolean editable;

    @Schema(description = "false when the field is not shown to the user: the client MUST send its presetValue on create")
    public boolean visible;

    @Schema(description = "parent create form config id (mapped only in MANAGED face mode)")
    public UUID faceWT001CreateFormId;

    @Schema(description = "twin pointer validator rule id, selecting this field among variants (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;

    @Schema(description = "field initializer featurer id defining the preset (raw config for the admin area, mapped only in MANAGED face mode)")
    public Integer fieldInitializerFeaturerId;

    @Schema(description = "field initializer params defining the preset (raw config for the admin area, mapped only in MANAGED face mode)")
    public Map<String, String> fieldInitializerParams;
}
