package org.twins.face.dto.rest.tc.tc001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinpointer.TwinPointerDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceTC001OptionV1")
public class FaceTC001OptionDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "option label")
    public String label;

    @Schema(description = "twin class search id")
    public UUID twinClassSearchId;

    @Schema(description = "Search named params values")
    public Map<String, String> twinClassSearchParams;

    @Schema(description = "class selector label")
    public String classSelectorLabel;

    @Schema(description = "option name label")
    public String optionLabel;

    @Schema(description = "head twin id")
    public UUID pointedHeadTwinId;

    @Schema(description = "twin class field search id")
    public UUID twinClassFieldSearchId;

    @Schema(description = "twin class id")
    public UUID twinClassId;

    @Schema(description = "Search named params values")
    public Map<String, String> twinClassFieldsSearchParams;

    @Schema(description = "parent config id (mapped only in MANAGED face mode)")
    public UUID faceTC001Id;

    @Schema(description = "twin pointer validator rule id (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;

    @Schema(description = "head twin pointer id (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerDTOv1.class, name = "headTwinPointer")
    public UUID headTwinPointerId;
}
