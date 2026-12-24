package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "CommentSearchConfigDuplicateV1")
public class CommentSearchConfigDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original comment search config id", example = DTOExamples.UUID_ID)
    public UUID originalCommentSearchConfigId;

    @Schema(description = "[optional] name of the copy. Default: the original name", example = DTOExamples.NAME)
    public String newName;

    @Schema(description = "copy predicates of the original too. Default: true", example = DTOExamples.BOOLEAN_TRUE)
    public Boolean duplicatePredicates;
}
