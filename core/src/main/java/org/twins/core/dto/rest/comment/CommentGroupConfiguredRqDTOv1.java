package org.twins.core.dto.rest.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.GroupConfiguredRqDTOv1;
import org.twins.core.enums.sort.CommentGroupField;

import java.util.Set;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "CommentGroupConfiguredRqV1")
public class CommentGroupConfiguredRqDTOv1 extends GroupConfiguredRqDTOv1 {
    @Schema(description = "search narrowing")
    public CommentSearchDTO narrow;

    @Size(max = 2)
    @Schema(description = "Group by fields")
    public Set<CommentGroupField> groupFields;
}
