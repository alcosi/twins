package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "CommentSearchPredicateListRsV1")
public class CommentSearchPredicateListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - comment search predicate list")
    public List<CommentSearchPredicateDTOv1> commentSearchPredicates;
}
