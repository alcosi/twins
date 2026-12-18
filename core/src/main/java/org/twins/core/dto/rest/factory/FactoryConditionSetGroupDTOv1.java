package org.twins.core.dto.rest.factory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.GroupDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.user.UserDTOv1;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "FactoryConditionSetGroupV1")
public class FactoryConditionSetGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "twin factory id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = FactoryDTOv1.class, name = "twinFactory")
    public UUID twinFactoryId;

    @Schema(description = "cachable flag")
    public Boolean cachable;

    @Schema(description = "created by user id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = UserDTOv1.class, name = "user")
    public UUID createdByUserId;
}
