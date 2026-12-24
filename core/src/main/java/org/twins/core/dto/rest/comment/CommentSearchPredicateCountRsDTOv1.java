package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "CommentSearchPredicateCountRsV1")
public class CommentSearchPredicateCountRsDTOv1 extends Response {
    @Schema(description = "comment search predicates count matching the search")
    public Long count;
}
