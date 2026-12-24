package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "CommentSearchConfigViewRsV1")
public class CommentSearchConfigViewRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - comment search config")
    public CommentSearchConfigDTOv1 commentSearchConfig;
}
