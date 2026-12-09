package org.twins.core.domain.comment;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.EntityDuplicate;

/**
 * Duplicate descriptor for a configured search: copies the header (newKey becomes the new name)
 * and all its predicates. Top-level entity — no parent.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CommentSearchConfigDuplicate extends EntityDuplicate<TwinCommentSearchEntity, Void> {
}
