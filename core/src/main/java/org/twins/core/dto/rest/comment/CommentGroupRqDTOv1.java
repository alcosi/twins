package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupRqDTOv1;
import org.twins.core.enums.sort.CommentGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "CommentGroupRqV1")
public class CommentGroupRqDTOv1 extends GroupRqDTOv1 {
    @Schema(description = "search params")
    public CommentSearchDTO search;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<CommentGroupField> groupFields;
}
