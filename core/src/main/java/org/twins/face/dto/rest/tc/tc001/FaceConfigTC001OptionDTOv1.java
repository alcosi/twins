package org.twins.face.dto.rest.tc.tc001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigTC001OptionV1")
public class FaceConfigTC001OptionDTOv1 {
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

    @Schema(description = "parent config id")
    public UUID faceTC001Id;

}
