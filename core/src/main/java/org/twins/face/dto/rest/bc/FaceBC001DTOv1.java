package org.twins.face.dto.rest.bc;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@Schema(name = "FaceBC001V1", description = "Breadcrumbs widget dto")
public class FaceBC001DTOv1 extends FaceDTOv1 {

    @Schema(description = "items list")
    private List<FaceBC001ItemDTOv1> items;

    @Schema(description = "twin pointer validator rule id (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    private UUID twinPointerValidatorRuleId;
}
