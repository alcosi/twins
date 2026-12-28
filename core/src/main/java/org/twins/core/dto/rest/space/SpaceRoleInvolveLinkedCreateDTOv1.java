package org.twins.core.dto.rest.space;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.i18n.I18nHasTranslation;
import org.twins.core.dto.rest.i18n.I18nSaveDTOv1;

import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "SpaceRoleInvolveLinkedCreateV1")
public class SpaceRoleInvolveLinkedCreateDTOv1 {
    @NotNull
    @Schema(description = "source space role id whose members are involved", example = DTOExamples.SPACE_ROLE_ID)
    public UUID propagationBySpaceRoleId;

    @NotNull
    @Schema(description = "link definition id", example = DTOExamples.LINK_ID)
    public UUID linkId;

    @NotNull
    @Schema(description = "true: source is link src and target is link dst; false: reverse", example = "false")
    public Boolean forwardElseBackward;

    @NotNull
    @Schema(description = "target space role id", example = DTOExamples.SPACE_ROLE_ID)
    public UUID spaceRoleId;

    @NotNull
    @I18nHasTranslation
    @Schema(description = "nameI18n")
    public I18nSaveDTOv1 nameI18n;

    @Schema(description = "descriptionI18n")
    public I18nSaveDTOv1 descriptionI18n;
}
