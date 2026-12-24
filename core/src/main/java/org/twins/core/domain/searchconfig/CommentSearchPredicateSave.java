package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class CommentSearchPredicateSave {
    private TwinCommentSearchPredicateEntity commentSearchPredicate;
}
