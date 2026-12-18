package org.twins.core.dto.rest.twinpointer;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.validator.TwinValidatorSetDTOv1;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "TwinPointerValidatorRuleV1")
public class TwinPointerValidatorRuleDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "twin pointer id")
    @RelatedObject(type = TwinPointerDTOv1.class, name = "twinPointer")
    public UUID twinPointerId;

    @Schema(description = "twin validator set id")
    @RelatedObject(type = TwinValidatorSetDTOv1.class, name = "twinValidatorSet")
    public UUID twinValidatorSetId;
}
