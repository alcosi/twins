package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;

@Data
@Accessors(chain = true)
@Schema(name = "CommentSearchPredicateDuplicateV1")
public class CommentSearchPredicateDuplicateDTOv1 {
    @NotNull
    @Schema(description = "original comment search predicate id", example = DTOExamples.UUID_ID)
    public UUID originalCommentSearchPredicateId;

    @Schema(description = "[optional] fill to copy into another comment search config. Default: the comment search config of the original", example = DTOExamples.SEARCH_ID)
    public UUID newCommentSearchConfigId;
}
